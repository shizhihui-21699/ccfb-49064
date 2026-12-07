package com.school.audit.engine;

import com.school.audit.model.AuditWarning;
import com.school.audit.model.PlanTrailEvent;
import com.school.audit.model.TrainingPlan;

import java.util.List;

/** {@link PlanResolver} 的结果：现行方案 + 选择轨迹 + 解析阶段告警。 */
public record ResolvedPlan(
        TrainingPlan governingPlan,
        List<PlanTrailEvent> trail,
        List<AuditWarning> warnings) {
}
