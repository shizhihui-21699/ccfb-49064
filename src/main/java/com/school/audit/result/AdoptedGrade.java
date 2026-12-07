package com.school.audit.result;

import com.school.audit.model.RetakePolicy;

/**
 * 一门课程的成绩采纳结果（重修口径处理后）。
 *
 * @param adoptedScore 最终用于毕业判定的成绩
 * @param highestScore 历次最高成绩
 * @param attemptCount 修读记录条数
 * @param passed       按所选口径是否合格
 */
public record AdoptedGrade(
        String courseCode,
        int adoptedScore,
        int highestScore,
        int attemptCount,
        boolean passed,
        RetakePolicy policy,
        String detail) {
}
