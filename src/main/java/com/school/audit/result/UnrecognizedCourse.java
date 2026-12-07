package com.school.audit.result;

/**
 * 成绩单上合格、但在现行方案中找不到任何认定依据的课程。
 * 服务不会对专业课擅自做替代：这类课程进入"待人工认定"清单，
 * 教务科补充替代对照/审批后重新审核即可改变结论。
 */
public record UnrecognizedCourse(
        String courseCode,
        String courseName,
        int adoptedScore,
        String reason) {
}
