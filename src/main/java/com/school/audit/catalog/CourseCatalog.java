package com.school.audit.catalog;

import com.school.audit.model.AuditDataException;
import com.school.audit.model.Course;
import com.school.audit.model.CourseCategory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 课程目录主数据：按代码索引，同时保留录入顺序（保证求解/报告结果可复现）。 */
public final class CourseCatalog {

    private final Map<String, Course> byCode = new LinkedHashMap<>();
    private final List<Course> ordered;

    public CourseCatalog(List<Course> courses) {
        this.ordered = List.copyOf(courses);
        for (Course course : courses) {
            Course previous = byCode.put(course.code(), course);
            if (previous != null) {
                throw new AuditDataException("课程代码重复: " + course.code()
                        + "（" + previous.name() + " / " + course.name() + "）");
            }
        }
    }

    public Optional<Course> find(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    public Course require(String code) {
        Course course = byCode.get(code);
        if (course == null) {
            throw new AuditDataException("课程目录中不存在课程代码: " + code);
        }
        return course;
    }

    public List<Course> all() {
        return ordered;
    }

    public List<Course> byCategory(CourseCategory category) {
        List<Course> result = new ArrayList<>();
        for (Course course : ordered) {
            if (course.category() == category) {
                result.add(course);
            }
        }
        return result;
    }
}
