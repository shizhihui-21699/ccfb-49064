package com.school.audit.model;

/**
 * 学生基本信息。
 *
 * @param enrollYear         入学年份（培养方案版本按此年份选择）
 * @param originalMajorCode 入学时录取专业代码（转专业前的原专业）
 */
public record Student(
        String id,
        String name,
        int enrollYear,
        String originalMajorCode) {

    public Student {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("学生学号不能为空");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("学生姓名不能为空");
        }
        if (enrollYear < 1990 || enrollYear > 2100) {
            throw new IllegalArgumentException("入学年份不合理: " + enrollYear);
        }
        if (originalMajorCode == null || originalMajorCode.isBlank()) {
            throw new IllegalArgumentException("原专业代码不能为空");
        }
    }
}
