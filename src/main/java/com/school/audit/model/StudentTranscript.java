package com.school.audit.model;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 学生成绩单（全部修读记录，同一课程可有多条：补考/重修）。
 */
public record StudentTranscript(String studentId, List<GradeAttempt> attempts) {

    public StudentTranscript {
        attempts = attempts == null ? List.of() : List.copyOf(attempts);
    }

    /** 按课程代码分组的全部修读记录（保持录入顺序）。 */
    public Map<String, List<GradeAttempt>> attemptsByCourse() {
        return attempts.stream().collect(Collectors.groupingBy(GradeAttempt::courseCode));
    }

    public List<GradeAttempt> attemptsOf(String courseCode) {
        return attempts.stream().filter(a -> a.courseCode().equals(courseCode)).toList();
    }
}
