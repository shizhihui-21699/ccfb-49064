package com.school.audit.engine;

import com.school.audit.catalog.CourseCatalog;
import com.school.audit.catalog.PlanRepository;
import com.school.audit.model.AuditPolicy;
import com.school.audit.model.AuditWarning;
import com.school.audit.model.Credits;
import com.school.audit.model.MinorPolicy;
import com.school.audit.model.PlanModule;
import com.school.audit.model.StudentCase;
import com.school.audit.model.TrainingPlan;
import com.school.audit.result.AdoptedGrade;
import com.school.audit.result.AuditResult;
import com.school.audit.result.CourseRecognition;
import com.school.audit.result.ModuleAudit;
import com.school.audit.result.MakeupPlan;
import com.school.audit.result.SlotAudit;

import java.util.ArrayList;
import java.util.List;

/**
 * 毕业资格审核服务（门面）。
 *
 * <p>典型用法：</p>
 * <pre>{@code
 * CourseCatalog catalog = new CourseCatalog(courses);
 * PlanRepository plans = new PlanRepository(plans);
 * AuditService service = new AuditService(catalog, plans);
 * AuditResult result = service.audit(studentCase);                 // 默认口径
 * AuditResult strict = service.audit(studentCase,
 *         AuditPolicy.defaults().withRetakePolicy(RetakePolicy.LAST));
 * }</pre>
 *
 * <p>本类是无状态线程安全的（依赖的主数据仓库构建后只读），可直接包成
 * Spring {@code @Service} 或 REST 端点使用。</p>
 */
public final class AuditService {

    private final CourseCatalog catalog;
    private final PlanResolver planResolver;
    private final GradeSelector gradeSelector = new GradeSelector();
    private final RecognitionEngine recognitionEngine;
    private final MakeupPlanner makeupPlanner;

    public AuditService(CourseCatalog catalog, PlanRepository planRepository) {
        this.catalog = catalog;
        this.planResolver = new PlanResolver(planRepository);
        this.recognitionEngine = new RecognitionEngine(catalog);
        this.makeupPlanner = new MakeupPlanner(catalog);
    }

    public AuditResult audit(StudentCase studentCase) {
        return audit(studentCase, AuditPolicy.defaults());
    }

    public AuditResult audit(StudentCase studentCase, AuditPolicy policy) {
        // 1. 确定现行方案（入学年份版本 → 转专业 → 换方案）
        ResolvedPlan resolved = planResolver.resolve(
                studentCase.student(), studentCase.transfers(), studentCase.planSwitches());
        TrainingPlan plan = resolved.governingPlan();

        List<AuditWarning> warnings = new ArrayList<>(resolved.warnings());

        // 2. 重修成绩采纳
        List<AdoptedGrade> grades = gradeSelector.select(
                studentCase.transcript(), catalog, policy);

        // 3. 课程认定
        RecognitionOutcome outcome = recognitionEngine.recognize(studentCase, policy, plan, grades);
        warnings.addAll(outcome.warnings());
        List<CourseRecognition> recognitions = outcome.recognitions();

        // 4. 逐模块审核（学分聚合 + 辅修封顶 + 课程槽）
        // 辅修可用学分（所有 MINOR_OFFSET 认定行的实际学分合计）
        Credits minorAvailable = recognitions.stream()
                .filter(CourseRecognition::minorCredit)
                .map(CourseRecognition::countedCredits)
                .reduce(Credits.ZERO, Credits::add);

        List<ModuleAudit> moduleAudits = new ArrayList<>();
        for (PlanModule module : plan.modules()) {
            Credits regularEarned = recognitions.stream()
                    .filter(r -> module.code().equals(r.moduleCode()) && !r.minorCredit())
                    .map(CourseRecognition::countedCredits)
                    .reduce(Credits.ZERO, Credits::add);

            Credits minorApplied = Credits.ZERO;
            MinorPolicy minorPolicy = policy.minorPolicy();
            if (minorPolicy != null && minorPolicy.enabled()
                    && minorPolicy.targetModuleCode().equals(module.code())
                    && !minorAvailable.isZero()) {
                minorApplied = minorAvailable.compareTo(minorPolicy.maxOffsetCredits()) > 0
                        ? minorPolicy.maxOffsetCredits() : minorAvailable;
                if (minorAvailable.compareTo(minorApplied) > 0) {
                    warnings.add(AuditWarning.info("MINOR_OFFSET_CAP",
                            "辅修合格学分共 " + minorAvailable + "，超过抵扣上限 "
                                    + minorPolicy.maxOffsetCredits() + "，本模块仅认定 "
                                    + minorApplied + "，其余 "
                                    + minorAvailable.subtract(minorApplied)
                                    + " 学分不计入主修毕业要求"));
                }
            }

            Credits earned = regularEarned.add(minorApplied);
            Credits gap = module.requiredCredits().compareTo(earned) > 0
                    ? module.requiredCredits().subtract(earned) : Credits.ZERO;

            List<SlotAudit> slotAudits = new ArrayList<>();
            for (var slot : module.slots()) {
                CourseRecognition evidence = recognitions.stream()
                        .filter(r -> r.satisfiedSlotIds().contains(slot.id()))
                        .findFirst().orElse(null);
                if (evidence != null) {
                    slotAudits.add(new SlotAudit(
                            slot.id(), slot.title(), slot.alternativeCourseCodes(),
                            true,
                            evidence.targetCourseCode() != null
                                    ? evidence.targetCourseCode() : evidence.sourceCourseCode(),
                            evidence.basis().name(), evidence.ruleId()));
                } else {
                    slotAudits.add(SlotAudit.unsatisfied(
                            slot.id(), slot.title(), slot.alternativeCourseCodes()));
                }
            }

            moduleAudits.add(new ModuleAudit(
                    module, module.requiredCredits(), regularEarned, minorApplied,
                    earned, gap, slotAudits));
        }

        // 5. 总学分核对（模块要求之和与方案总学分的主数据一致性）
        Credits totalRequired = plan.totalCredits();
        Credits sumModuleRequired = plan.sumOfModuleRequiredCredits();
        if (totalRequired.compareTo(sumModuleRequired) != 0) {
            warnings.add(AuditWarning.warning("PLAN_TOTAL_MISMATCH",
                    "方案 " + plan.id() + " 总学分要求 " + totalRequired
                            + " 与各模块要求之和 " + sumModuleRequired
                            + " 不一致，毕业判定以方案总学分 " + totalRequired + " 为准"));
        }
        Credits totalEarned = moduleAudits.stream()
                .map(ModuleAudit::earnedCredits).reduce(Credits.ZERO, Credits::add);
        Credits totalGap = totalRequired.compareTo(totalEarned) > 0
                ? totalRequired.subtract(totalEarned) : Credits.ZERO;

        // 6. 毕业判定：所有模块达标（课程槽全过 + 模块学分无缺口）且总学分达标。
        //    待人工认定课程不额外否决结论——若它支撑某个要求，对应模块/槽位已不达标；
        //    pending 清单作为教务科复核项在报告中单独列出。
        boolean graduable = moduleAudits.stream().allMatch(ModuleAudit::satisfied)
                && totalGap.isZero();

        // 7. 最少门数补修计划
        MakeupPlan makeupPlan = makeupPlanner.plan(
                moduleAudits, recognitions, outcome.pending(), grades);

        return new AuditResult(
                studentCase.student(), policy, plan, resolved.trail(),
                graduable, moduleAudits, totalRequired, totalEarned, totalGap,
                grades, recognitions, outcome.pending(),
                List.copyOf(warnings), makeupPlan);
    }
}
