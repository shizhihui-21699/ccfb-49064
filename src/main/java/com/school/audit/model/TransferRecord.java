package com.school.audit.model;

/**
 * 转专业记录。学生从 {@code fromMajorCode} 转入 {@code toMajorCode}，
 * 审核时执行转入专业<b>同年级</b>（按学生入学年份）的培养方案。
 *
 * @param order         同一学生多条记录时的先后顺序（从 1 开始）
 * @param approved      是否经教务审批通过（未审批的记录不改变执行方案）
 */
public record TransferRecord(
        String id,
        String studentId,
        String fromMajorCode,
        String toMajorCode,
        String effectiveTerm,
        int order,
        boolean approved,
        String note) {

    public TransferRecord(String id, String studentId, String fromMajorCode,
                           String toMajorCode, String effectiveTerm, int order, boolean approved) {
        this(id, studentId, fromMajorCode, toMajorCode, effectiveTerm, order, approved, null);
    }

    public TransferRecord {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("转专业记录 id 不能为空");
        }
        if (order < 1) {
            throw new IllegalArgumentException("order 必须从 1 开始");
        }
    }
}
