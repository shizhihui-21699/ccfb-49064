package com.school.audit.model;

import java.util.List;
import java.util.Objects;

/**
 * 方案中的一个课程槽（毕业要求中的"一门课"或"若干门中任选其一"）。
 *
 * <p>{@code alternativeCourseCodes} 只有一个代码时是必修课；多个代码时是
 * "任选其一"的限选要求（如 "CS201 数据结构" 或 "CS201H 荣誉数据结构"），
 * 通过其中任意一门即满足该槽。</p>
 */
public record CourseSlot(
        String id,
        String moduleCode,
        String title,
        List<String> alternativeCourseCodes) {

    public CourseSlot {
        Objects.requireNonNull(id, "slotId");
        Objects.requireNonNull(moduleCode, "moduleCode");
        Objects.requireNonNull(title, "title");
        if (id.isBlank() || moduleCode.isBlank() || title.isBlank()) {
            throw new IllegalArgumentException("课程槽 id/moduleCode/title 不能为空");
        }
        if (alternativeCourseCodes == null || alternativeCourseCodes.isEmpty()) {
            throw new IllegalArgumentException("课程槽 " + id + " 至少需要一门备选课程");
        }
        alternativeCourseCodes = List.copyOf(alternativeCourseCodes);
    }

    /** 单课程必修槽。 */
    public CourseSlot(String id, String moduleCode, String title, String courseCode) {
        this(id, moduleCode, title, List.of(courseCode));
    }
}
