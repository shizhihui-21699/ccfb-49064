package com.school.audit.engine;

import com.school.audit.catalog.CourseCatalog;
import com.school.audit.model.Course;
import com.school.audit.model.Credits;
import com.school.audit.model.ElectivePool;
import com.school.audit.result.AdoptedGrade;
import com.school.audit.result.CourseRecognition;
import com.school.audit.result.MakeupItem;
import com.school.audit.result.ModuleAudit;
import com.school.audit.result.ModuleMakeup;
import com.school.audit.result.MakeupPlan;
import com.school.audit.result.SlotAudit;
import com.school.audit.result.UnrecognizedCourse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 补修计划构建：对每个未通过模块，先为缺失课程槽选定必修复修课程，
 * 再用 {@link MinCreditCoverSolver} 在模块选修池候选中求"门数最少"的学分凑法。
 * 模块间按顺序去重，避免同一门课被推荐到两个模块。
 */
public final class MakeupPlanner {

    private final CourseCatalog catalog;

    public MakeupPlanner(CourseCatalog catalog) {
        this.catalog = catalog;
    }

    public MakeupPlan plan(List<ModuleAudit> moduleAudits,
                           List<CourseRecognition> recognitions,
                           List<UnrecognizedCourse> pending,
                           List<AdoptedGrade> adoptedGrades) {
        Set<String> usedCodes = new HashSet<>();
        for (CourseRecognition r : recognitions) {
            usedCodes.add(r.sourceCourseCode());
            if (r.targetCourseCode() != null) {
                usedCodes.add(r.targetCourseCode());
            }
        }
        adoptedGrades.stream().filter(AdoptedGrade::passed)
                .map(AdoptedGrade::courseCode).forEach(usedCodes::add);
        pending.forEach(u -> usedCodes.add(u.courseCode()));

        Set<String> plannedCodes = new HashSet<>();
        List<ModuleAudit> unsatisfied = moduleAudits.stream()
                .filter(a -> !a.satisfied()).toList();

        // 第一遍：缺失课程槽 → 必修/限选补修课程（每槽选学分最大、代码最小的备选，
        // 因为槽位门数固定为 1，选高学分备选只会更有利于补齐模块学分缺口）
        Map<String, List<MakeupItem>> forcedByModule = new LinkedHashMap<>();
        Map<String, Credits> forcedCreditsByModule = new LinkedHashMap<>();
        for (ModuleAudit audit : unsatisfied) {
            List<MakeupItem> forced = new ArrayList<>();
            Credits forcedCredits = Credits.ZERO;
            for (SlotAudit slot : audit.missingSlots()) {
                Course chosen = chooseAlternative(slot.alternatives());
                String reason = "课程槽「" + slot.title() + "」未通过，必须修读"
                        + (slot.alternatives().size() > 1 ? "（多门备选任选其一，已推荐学分最有利的 "
                                + chosen.code() + "）" : "（必修课）");
                forced.add(new MakeupItem(chosen.code(), chosen.name(), chosen.credits(),
                        reason, slot.slotId()));
                forcedCredits = forcedCredits.add(chosen.credits());
                plannedCodes.add(chosen.code());
            }
            forcedByModule.put(audit.module().code(), forced);
            forcedCreditsByModule.put(audit.module().code(), forcedCredits);
        }

        // 第二遍：学分缺口 → 最少门数选修组合
        List<ModuleMakeup> moduleMakeups = new ArrayList<>();
        boolean allFeasible = true;
        int totalCourses = 0;

        for (ModuleAudit audit : unsatisfied) {
            String moduleCode = audit.module().code();
            List<MakeupItem> forced = forcedByModule.get(moduleCode);
            Credits forcedCredits = forcedCreditsByModule.get(moduleCode);

            Credits residualGap = audit.creditGap().compareTo(forcedCredits) > 0
                    ? audit.creditGap().subtract(forcedCredits) : Credits.ZERO;

            List<MakeupCourseOption> options = collectElectiveOptions(audit, usedCodes, plannedCodes);
            MinCreditCoverSolver solver = new MinCreditCoverSolver(options, residualGap);
            MinCreditCoverSolver.CoverResult cover = solver.solve();

            List<MakeupItem> electivePicks = new ArrayList<>();
            for (int index : cover.pickedIndices()) {
                MakeupCourseOption option = options.get(index);
                electivePicks.add(new MakeupItem(
                        option.code(), option.name(), option.credits(),
                        "补齐模块学分缺口 " + audit.creditGap() + " 的最少门数凑法（"
                                + option.credits() + " 学分）", null));
                plannedCodes.add(option.code());
            }
            electivePicks.sort(Comparator.comparing(MakeupItem::courseCode));

            Credits electiveCredits = electivePicks.stream()
                    .map(MakeupItem::credits).reduce(Credits.ZERO, Credits::add);
            Credits addedCredits = forcedCredits.add(electiveCredits);
            Credits projectedGap = audit.creditGap().compareTo(addedCredits) > 0
                    ? audit.creditGap().subtract(addedCredits) : Credits.ZERO;

            boolean feasible = cover.feasible() && projectedGap.isZero();
            if (!feasible) {
                allFeasible = false;
            }
            moduleMakeups.add(new ModuleMakeup(
                    moduleCode, audit.module().name(), audit.creditGap(),
                    forced, electivePicks, addedCredits, projectedGap, feasible));
            totalCourses += forced.size() + electivePicks.size();
        }

        return new MakeupPlan(List.copyOf(moduleMakeups), totalCourses, allFeasible);
    }

    private List<MakeupCourseOption> collectElectiveOptions(ModuleAudit audit,
                                                            Set<String> usedCodes,
                                                            Set<String> plannedCodes) {
        List<MakeupCourseOption> options = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ElectivePool pool : audit.module().pools()) {
            for (Course course : catalog.all()) {
                if (!pool.accepts(course)) {
                    continue;
                }
                if (usedCodes.contains(course.code()) || plannedCodes.contains(course.code())
                        || !seen.add(course.code())) {
                    continue;
                }
                options.add(new MakeupCourseOption(course.code(), course.name(), course.credits()));
            }
        }
        options.sort(Comparator.comparing(MakeupCourseOption::code));
        return options;
    }

    private Course chooseAlternative(List<String> alternatives) {
        Course best = null;
        for (String code : alternatives) {
            Course candidate = catalog.require(code);
            if (best == null
                    || candidate.credits().compareTo(best.credits()) > 0
                    || (candidate.credits().equals(best.credits())
                    && candidate.code().compareTo(best.code()) < 0)) {
                best = candidate;
            }
        }
        return best;
    }
}
