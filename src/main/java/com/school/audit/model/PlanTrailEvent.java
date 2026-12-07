package com.school.audit.model;

/**
 * 方案选择轨迹中的一个事件，用于向教务科说明"这个学生最终按哪版方案审核、为什么"。
 *
 * @param seq       事件序号（从 1 开始）
 * @param kind      事件类型：INITIAL / VERSION_FALLBACK / TRANSFER / PLAN_SWITCH
 * @param fromPlanId 切换前方案 id（可为 null）
 * @param toPlanId   切换后方案 id
 * @param detail     人类可读说明
 */
public record PlanTrailEvent(
        int seq,
        String kind,
        String fromPlanId,
        String toPlanId,
        String detail) {

    public static PlanTrailEvent initial(int seq, String planId, String detail) {
        return new PlanTrailEvent(seq, "INITIAL", null, planId, detail);
    }

    public static PlanTrailEvent fallback(int seq, String planId, String detail) {
        return new PlanTrailEvent(seq, "VERSION_FALLBACK", null, planId, detail);
    }

    public static PlanTrailEvent transfer(int seq, String fromPlanId, String toPlanId, String detail) {
        return new PlanTrailEvent(seq, "TRANSFER", fromPlanId, toPlanId, detail);
    }

    public static PlanTrailEvent planSwitch(int seq, String fromPlanId, String toPlanId, String detail) {
        return new PlanTrailEvent(seq, "PLAN_SWITCH", fromPlanId, toPlanId, detail);
    }
}
