package com.school.audit.model;

/**
 * 换方案（培养方案版本切换）记录。培养方案修订后，经审批允许学生从旧版本
 * 切换到新版本执行；{@code toPlanId} 为切换后执行的方案。
 *
 * @param order    同一学生多条记录时的先后顺序
 * @param approved 是否审批通过
 */
public record PlanSwitchRecord(
        String id,
        String studentId,
        String fromPlanId,
        String toPlanId,
        String effectiveTerm,
        int order,
        boolean approved,
        String reason) {

    public PlanSwitchRecord(String id, String studentId, String fromPlanId,
                             String toPlanId, String effectiveTerm, int order, boolean approved) {
        this(id, studentId, fromPlanId, toPlanId, effectiveTerm, order, approved, null);
    }

    public PlanSwitchRecord {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("换方案记录 id 不能为空");
        }
        if (toPlanId == null || toPlanId.isBlank()) {
            throw new IllegalArgumentException("目标方案 id 不能为空");
        }
        if (order < 1) {
            throw new IllegalArgumentException("order 必须从 1 开始");
        }
    }
}
