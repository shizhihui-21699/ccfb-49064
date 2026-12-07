package com.school.audit.engine;

import com.school.audit.catalog.CourseCatalog;
import com.school.audit.model.AuditDataException;
import com.school.audit.model.AuditPolicy;
import com.school.audit.model.AuditWarning;
import com.school.audit.model.Course;
import com.school.audit.model.CourseCategory;
import com.school.audit.model.Credits;
import com.school.audit.model.SubstitutionCreditBasis;
import com.school.audit.model.SubstitutionRule;
import com.school.audit.model.StudentCase;
import com.school.audit.model.TrainingPlan;
import com.school.audit.result.AdoptedGrade;
import com.school.audit.result.CourseRecognition;
import com.school.audit.result.MappingBasis;
import com.school.audit.result.UnrecognizedCourse;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 课程认定引擎：把每门<b>已合格</b>的修读课程映射到现行培养方案的要求上。
 *
 * <p>认定优先级（口径明确度从高到低）：</p>
 * <ol>
 *   <li><b>已审批替代规则</b>：课程顶替课程 / 课程认定学分；未审批规则不采纳但告警；</li>
 *   <li><b>课程代码直接对应</b>：成绩单课程代码就是方案课程（含同代码公共课互认）；</li>
 *   <li><b>学分池资格匹配</b>：课程代码/类别落入模块选修池；</li>
 *   <li><b>辅修通道</b>：类别为 MINOR 的课程进入辅修抵扣（上限在聚合层处理）；</li>
 *   <li><b>公共基础课课程族自动互认</b>（默认开启）：仅 PUBLIC_BASIC 且同 family，
 *       按学校常见"全校统一公共课随学籍互认"口径补位，留 REVIEW 告警；</li>
 *   <li><b>待人工认定</b>：专业课无依据绝不自动替代，进入 pending 清单。</li>
 * </ol>
 * 一门课程只产生一条认定、学分只计一次。
 */
public final class RecognitionEngine {

    private final CourseCatalog catalog;

    public RecognitionEngine(CourseCatalog catalog) {
        this.catalog = catalog;
    }

    public RecognitionOutcome recognize(StudentCase studentCase,
                                       AuditPolicy policy,
                                       TrainingPlan plan,
                                       List<AdoptedGrade> adoptedGrades) {
        PlanIndex index = new PlanIndex(plan, catalog);
        List<CourseRecognition> recognitions = new ArrayList<>();
        List<UnrecognizedCourse> pending = new ArrayList<>();
        List<AuditWarning> warnings = new ArrayList<>();

        List<SubstitutionRule> rules = studentCase.substitutionRules();
        List<SubstitutionRule> activeRules = rules.stream()
                .filter(r -> r.approved() && appliesToPlan(r, plan))
                .toList();
        for (SubstitutionRule rule : rules) {
            if (!rule.approved()) {
                warnings.add(AuditWarning.warning("RULE_NOT_APPROVED",
                        "替代规则 " + rule.id() + "（" + rule.sourceCourseCode() + " → "
                                + (rule.isCourseSubstitution() ? rule.targetCourseCode()
                                : rule.targetModuleCode()) + "）未经审批，未参与认定"));
            } else if (!appliesToPlan(rule, plan)) {
                warnings.add(AuditWarning.info("RULE_PLAN_SCOPE_MISMATCH",
                        "替代规则 " + rule.id() + " 适用于方案 " + rule.appliesToPlanId()
                                + "，与现行方案 " + plan.id() + " 不符，未参与认定"));
            }
        }

        for (AdoptedGrade grade : adoptedGrades) {
            if (!grade.passed()) {
                continue; // 不合格课程不产生学分认定；缺失槽位由模块审核与补修计划体现
            }
            String code = grade.courseCode();
            Course source = catalog.find(code).orElse(null);
            String sourceName = source != null ? source.name() : code;

            SubstitutionRule rule = findMatchingRule(activeRules, code);
            if (rule != null) {
                if (activeRules.stream().filter(r -> r.sourceCourseCode().equals(code)).count() > 1) {
                    warnings.add(AuditWarning.warning("RULE_MULTIPLE_MATCH",
                            "课程 " + code + " 命中多条有效替代规则，按规则顺序采用 " + rule.id()));
                }
                recognitions.add(applyRule(rule, source, sourceName, grade, policy, plan, index, warnings));
                continue;
            }

            List<PlanIndex.SlotRef> directSlots = index.slotsForCourseCode(code);
            if (!directSlots.isEmpty()) {
                recognitions.add(directRecognition(code, sourceName, grade, source, directSlots));
                continue;
            }

            if (source != null) {
                List<com.school.audit.model.ElectivePool> pools = index.poolsAccepting(source);
                if (!pools.isEmpty()) {
                    com.school.audit.model.ElectivePool pool = pools.get(0);
                    recognitions.add(new CourseRecognition(
                            code, sourceName, grade.adoptedScore(), source.credits(),
                            MappingBasis.POOL_MATCH, pool.moduleCode(), List.of(),
                            code, null, false,
                            "课程符合学分池 " + pool.id() + "（" + pool.name() + "）资格，"
                                    + "计 " + source.credits() + " 学分入模块 " + pool.moduleCode()));
                    continue;
                }

                if (source.category() == CourseCategory.MINOR) {
                    String targetModule = policy.minorPolicy() != null && policy.minorPolicy().enabled()
                            ? policy.minorPolicy().targetModuleCode() : null;
                    String note = policy.minorPolicy() != null
                            ? "辅修课程，进入辅修抵扣通道；抵扣目标模块 " + targetModule
                              + "，上限 " + policy.minorPolicy().maxOffsetCredits() + " 学分（超出部分不计）"
                            : "辅修课程但未配置辅修抵扣政策，暂不抵扣";
                    recognitions.add(new CourseRecognition(
                            code, sourceName, grade.adoptedScore(), source.credits(),
                            MappingBasis.MINOR_OFFSET, targetModule, List.of(),
                            code, null, true, note));
                    continue;
                }

                if (policy.autoPublicFamilyRecognition()
                        && source.category() == CourseCategory.PUBLIC_BASIC
                        && source.family() != null && !source.family().isBlank()) {
                    CourseRecognition familyRec = tryFamilyRecognition(
                            source, grade, index, recognitions, warnings);
                    if (familyRec != null) {
                        recognitions.add(familyRec);
                        continue;
                    }
                }
            }

            // 无任何认定依据：不擅自替代专业课，列入待人工认定
            String reason = buildPendingReason(code, source, rules);
            pending.add(new UnrecognizedCourse(code, sourceName, grade.adoptedScore(), reason));
            warnings.add(AuditWarning.review("UNRECOGNIZED_COURSE",
                    "已合格课程 " + code + "《" + sourceName + "》（" + grade.adoptedScore()
                            + "分）在现行方案 " + plan.id() + " 下无认定依据：" + reason));
        }

        return new RecognitionOutcome(List.copyOf(recognitions), List.copyOf(pending),
                List.copyOf(warnings));
    }

    private static boolean appliesToPlan(SubstitutionRule rule, TrainingPlan plan) {
        String scope = rule.appliesToPlanId();
        return scope == null || scope.isBlank() || scope.equals(plan.id());
    }

    private static SubstitutionRule findMatchingRule(List<SubstitutionRule> rules, String sourceCode) {
        for (SubstitutionRule rule : rules) {
            if (rule.sourceCourseCode().equals(sourceCode)) {
                return rule;
            }
        }
        return null;
    }

    private CourseRecognition applyRule(SubstitutionRule rule, Course source, String sourceName,
                                         AdoptedGrade grade, AuditPolicy policy,
                                         TrainingPlan plan, PlanIndex index,
                                         List<AuditWarning> warnings) {
        int score = grade.adoptedScore();
        String sourceCode = rule.sourceCourseCode();

        if (rule.isCourseSubstitution()) {
            String targetCode = rule.targetCourseCode();
            Course target = catalog.find(targetCode)
                    .orElseThrow(() -> new AuditDataException(
                            "替代规则 " + rule.id() + " 的目标课程在课程目录中不存在: " + targetCode));
            List<PlanIndex.SlotRef> refs = index.slotsForCourseCode(targetCode);
            List<String> slotIds = refs.stream().map(PlanIndex.SlotRef::slotId).toList();

            String moduleCode = rule.targetModuleCode();
            if (moduleCode == null || moduleCode.isBlank()) {
                moduleCode = !refs.isEmpty() ? refs.get(0).moduleCode()
                        : index.moduleForCourseCode(targetCode);
            }
            if (moduleCode == null || plan.module(moduleCode).isEmpty()) {
                warnings.add(AuditWarning.warning("SUBSTITUTION_TARGET_UNPLACED",
                        "替代规则 " + rule.id() + " 的目标课程 " + targetCode
                                + " 未落在方案 " + plan.id() + " 的任何模块/槽位中，学分无法归属"));
            }

            Credits counted;
            if (rule.recognizedCredits() != null) {
                counted = rule.recognizedCredits();
            } else if (policy.substitutionCreditBasis() == SubstitutionCreditBasis.TARGET_PLAN_COURSE) {
                counted = target.credits();
            } else {
                counted = source != null ? source.credits() : target.credits();
            }

            String note = "按替代规则 " + rule.id() + " 认定：" + sourceCode + "《" + sourceName
                    + "》→ " + targetCode + "《" + target.name() + "》；计 " + counted
                    + " 学分（口径：" + policy.substitutionCreditBasis().label() + "）"
                    + (slotIds.isEmpty() ? "；目标课程不对应具体课程槽" : "；满足课程槽 " + slotIds);
            return new CourseRecognition(sourceCode, sourceName, score, counted,
                    MappingBasis.SUBSTITUTION_RULE, moduleCode, slotIds,
                    targetCode, rule.id(), false, note);
        }

        // 课程认定学分到模块
        String moduleCode = rule.targetModuleCode();
        if (plan.module(moduleCode).isEmpty()) {
            throw new AuditDataException("替代规则 " + rule.id() + " 的目标模块在方案 "
                    + plan.id() + " 中不存在: " + moduleCode);
        }
        Credits counted = rule.recognizedCredits() != null
                ? rule.recognizedCredits()
                : (source != null ? source.credits() : Credits.ZERO);
        String note = "按替代规则 " + rule.id() + " 学分认定：" + sourceCode + "《" + sourceName
                + "》的 " + counted + " 学分计入模块 " + moduleCode
                + (rule.note() != null ? "（" + rule.note() + "）" : "");
        return new CourseRecognition(sourceCode, sourceName, score, counted,
                MappingBasis.SUBSTITUTION_RULE, moduleCode, List.of(),
                null, rule.id(), false, note);
    }

    private CourseRecognition directRecognition(String code, String sourceName, AdoptedGrade grade,
                                                Course source, List<PlanIndex.SlotRef> slots) {
        List<String> slotIds = slots.stream().map(PlanIndex.SlotRef::slotId).toList();
        String moduleCode = slots.get(0).moduleCode();
        Credits credits = source != null ? source.credits() : Credits.ZERO;
        return new CourseRecognition(code, sourceName, grade.adoptedScore(), credits,
                MappingBasis.DIRECT_CODE, moduleCode, slotIds, code, null, false,
                "课程代码与现行方案课程直接对应，计 " + credits + " 学分，满足课程槽 " + slotIds);
    }

    private CourseRecognition tryFamilyRecognition(Course source, AdoptedGrade grade,
                                                   PlanIndex index,
                                                   List<CourseRecognition> recognitions,
                                                   List<AuditWarning> warnings) {
        List<PlanIndex.SlotRef> familySlots = index.slotsForFamily(source.family());
        if (familySlots.isEmpty()) {
            return null;
        }
        Set<String> alreadySatisfied = recognitions.stream()
                .flatMap(r -> r.satisfiedSlotIds().stream())
                .collect(Collectors.toSet());
        PlanIndex.SlotRef chosen = familySlots.stream()
                .filter(ref -> !alreadySatisfied.contains(ref.slotId()))
                .findFirst()
                .orElse(familySlots.get(0));
        Course target = index.targetCourseForFamily(chosen, source.family());

        warnings.add(AuditWarning.review("PUBLIC_FAMILY_AUTO",
                "公共基础课 " + source.code() + "《" + source.name()
                        + "》与方案槽 " + chosen.slotId() + " 的 " + target.code()
                        + "《" + target.name() + "》同属课程族 " + source.family()
                        + "，按公共课随学籍互认的常见口径自动认定，请教务科复核"));

        return new CourseRecognition(
                source.code(), source.name(), grade.adoptedScore(), target.credits(),
                MappingBasis.PUBLIC_FAMILY_AUTO, chosen.moduleCode(),
                List.of(chosen.slotId()), target.code(), null, false,
                "公共基础课课程族自动互认（待复核）：" + source.code() + " → " + target.code()
                        + "，按目标课程计 " + target.credits() + " 学分");
    }

    private static String buildPendingReason(String code, Course source, List<SubstitutionRule> rules) {
        boolean hasUnapproved = rules.stream()
                .anyMatch(r -> r.sourceCourseCode().equals(code) && !r.approved());
        boolean hasScopeMismatch = rules.stream()
                .anyMatch(r -> r.sourceCourseCode().equals(code) && r.approved());
        if (source == null) {
            return "成绩单课程代码不在课程目录主数据中，无法核对学分与类别";
        }
        if (hasUnapproved) {
            return "存在针对该课程但尚未审批的替代规则，审批前不得自动认定";
        }
        if (hasScopeMismatch) {
            return "存在替代规则但适用于其他方案版本，与当前执行方案不匹配";
        }
        return "现行方案无同代码课程、无有效替代规则，且不属于可自动互认的公共基础课课程族；"
                + "按口径不擅自替代专业课，需教务科补对照认定";
    }
}
