package com.school.audit.result;

import com.school.audit.model.Credits;

import java.util.List;

/**
 * 一条已合格修读课程的认定结论：它按什么依据、以多少学分、落到哪个模块、
 * 满足了哪些课程槽。
 *
 * @param countedCredits 实际计入毕业学分统计的学分（替代时可能取目标课程学分）
 * @param moduleCode     学分归属模块；无法归属时为 {@code null}
 * @param satisfiedSlotIds 满足的课程槽 id 列表（同一代码可能是多个槽的备选）
 * @param targetCourseCode 替代/对应到的方案课程代码
 * @param ruleId         使用的替代规则 id
 * @param minorCredit    是否为辅修课程抵扣通道
 * @param note           认定说明/口径留痕
 */
public record CourseRecognition(
        String sourceCourseCode,
        String sourceCourseName,
        int adoptedScore,
        Credits countedCredits,
        MappingBasis basis,
        String moduleCode,
        List<String> satisfiedSlotIds,
        String targetCourseCode,
        String ruleId,
        boolean minorCredit,
        String note) {

    public CourseRecognition {
        satisfiedSlotIds = satisfiedSlotIds == null ? List.of() : List.copyOf(satisfiedSlotIds);
    }

    public static CourseRecognition simple(String sourceCode, String sourceName, int score,
                                           Credits credits, MappingBasis basis, String moduleCode,
                                           List<String> slotIds, String note) {
        return new CourseRecognition(sourceCode, sourceName, score, credits, basis,
                moduleCode, slotIds, null, null, basis == MappingBasis.MINOR_OFFSET, note);
    }
}
