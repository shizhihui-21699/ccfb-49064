package com.school.audit.result;

import com.school.audit.model.AuditPolicy;
import com.school.audit.model.AuditWarning;
import com.school.audit.model.PlanTrailEvent;
import com.school.audit.model.Student;
import com.school.audit.model.TrainingPlan;

import java.util.List;

/**
 * 一次毕业资格审核的完整结果。
 *
 * <p>{@code graduable=true} 表示在当前口径与已认定依据下，所有课程槽与
 * 各模块/总学分要求均满足；否则为 {@code false}，并通过
 * {@link #moduleAudits()}、{@link #pendingRecognition()}、{@link #makeupPlan()}
 * 列出差距与最少门数补修方案。</p>
 */
public record AuditResult(
        Student student,
        AuditPolicy policy,
        TrainingPlan governingPlan,
        List<PlanTrailEvent> planTrail,
        boolean graduable,
        List<ModuleAudit> moduleAudits,
        com.school.audit.model.Credits totalRequired,
        com.school.audit.model.Credits totalEarned,
        com.school.audit.model.Credits totalGap,
        List<AdoptedGrade> adoptedGrades,
        List<CourseRecognition> recognitions,
        List<UnrecognizedCourse> pendingRecognition,
        List<AuditWarning> warnings,
        MakeupPlan makeupPlan) {

    public AuditResult {
        planTrail = planTrail == null ? List.of() : List.copyOf(planTrail);
        moduleAudits = moduleAudits == null ? List.of() : List.copyOf(moduleAudits);
        adoptedGrades = adoptedGrades == null ? List.of() : List.copyOf(adoptedGrades);
        recognitions = recognitions == null ? List.of() : List.copyOf(recognitions);
        pendingRecognition = pendingRecognition == null ? List.of() : List.copyOf(pendingRecognition);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public List<ModuleAudit> unsatisfiedModules() {
        return moduleAudits.stream().filter(m -> !m.satisfied()).toList();
    }

    /** 所有未满足课程槽的汇总（跨模块）。 */
    public List<SlotAudit> missingSlots() {
        return moduleAudits.stream().flatMap(m -> m.missingSlots().stream()).toList();
    }
}
