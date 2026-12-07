package com.school.audit.model;

import java.util.Objects;

/**
 * 课程目录中的一门课（培养方案课程主数据）。
 *
 * @param code      课程代码（全局唯一）
 * @param name      课程名称
 * @param credits  学分
 * @param category 课程类别
 * @param family    课程族键：同一族的公共基础课视为同口径课程（如 CALC_A 高等数学），
 *                  用于转专业时公共课自动互认；可为 {@code null}
 * @param passScore 该课程及格线（默认 60）
 */
public record Course(
        String code,
        String name,
        Credits credits,
        CourseCategory category,
        String family,
        int passScore) {

    public Course {
        Objects.requireNonNull(code, "courseCode");
        Objects.requireNonNull(name, "courseName");
        Objects.requireNonNull(credits, "credits");
        Objects.requireNonNull(category, "category");
        if (code.isBlank()) {
            throw new IllegalArgumentException("课程代码不能为空");
        }
        if (passScore < 0 || passScore > 100) {
            throw new IllegalArgumentException("及格线应在 0..100: " + passScore);
        }
    }

    public Course(String code, String name, double credits, CourseCategory category) {
        this(code, name, Credits.of(credits), category, null, 60);
    }

    public Course(String code, String name, Credits credits, CourseCategory category) {
        this(code, name, credits, category, null, 60);
    }

    public Course(String code, String name, double credits, CourseCategory category, String family) {
        this(code, name, Credits.of(credits), category, family, 60);
    }

    public boolean isPass(int score) {
        return score >= passScore;
    }
}
