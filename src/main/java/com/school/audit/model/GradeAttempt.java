package com.school.audit.model;

/**
 * 成绩单上的一条修读记录（一次修读/补考/重修）。
 *
 * @param courseCode 课程代码
 * @param term       学期，如 "2021-2022-1"
 * @param sequence   同一课程的第几次修读，从 1 开始，按时间递增；用于确定"最后一次"
 * @param score      百分制成绩（缺考按 0 处理）
 * @param kind       修读类型
 */
public record GradeAttempt(
        String courseCode,
        String term,
        int sequence,
        int score,
        AttemptKind kind) {

    public GradeAttempt(String courseCode, String term, int sequence, int score) {
        this(courseCode, term, sequence, score, AttemptKind.NORMAL);
    }

    public GradeAttempt {
        if (courseCode == null || courseCode.isBlank()) {
            throw new IllegalArgumentException("courseCode 不能为空");
        }
        if (sequence < 1) {
            throw new IllegalArgumentException("修读次序必须从 1 开始: " + sequence);
        }
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("成绩应在 0..100: " + score);
        }
        if (kind == null) {
            kind = AttemptKind.NORMAL;
        }
    }
}
