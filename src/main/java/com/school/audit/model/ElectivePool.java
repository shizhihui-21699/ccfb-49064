package com.school.audit.model;

import java.util.Objects;
import java.util.Set;

/**
 * 模块内的学分池：池内课程的学分可以累计满足模块学分要求。
 * 资格判定支持三种口径（可组合）：显式课程代码集合、课程类别集合、
 * {@code acceptAll=true}（任意课程，用于"自由选修"池，使用时应谨慎）。
 */
public record ElectivePool(
        String id,
        String moduleCode,
        String name,
        Set<String> eligibleCourseCodes,
        Set<CourseCategory> eligibleCategories,
        boolean acceptAll) {

    public ElectivePool {
        Objects.requireNonNull(id, "poolId");
        Objects.requireNonNull(moduleCode, "moduleCode");
        Objects.requireNonNull(name, "name");
        eligibleCourseCodes = eligibleCourseCodes == null ? Set.of() : Set.copyOf(eligibleCourseCodes);
        eligibleCategories = eligibleCategories == null ? Set.of() : Set.copyOf(eligibleCategories);
        if (!acceptAll && eligibleCourseCodes.isEmpty() && eligibleCategories.isEmpty()) {
            throw new IllegalArgumentException("学分池 " + id + " 未定义任何 eligible 口径");
        }
    }

    public ElectivePool(String id, String moduleCode, String name, Set<String> eligibleCourseCodes) {
        this(id, moduleCode, name, eligibleCourseCodes, Set.of(), false);
    }

    public boolean accepts(Course course) {
        Objects.requireNonNull(course, "course");
        return acceptAll
                || eligibleCourseCodes.contains(course.code())
                || eligibleCategories.contains(course.category());
    }
}
