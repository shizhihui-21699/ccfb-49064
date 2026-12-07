package com.school.audit.result;

import java.util.List;

/**
 * 一个课程槽的审核状态。
 *
 * @param alternatives 槽位的全部备选课程代码
 * @param satisfiedByCourseCode 实际满足该槽的课程代码（学生成绩单课程或替代目标课程）
 * @param mappingBasis 认定依据
 * @param ruleId       若经替代规则认定，规则 id
 */
public record SlotAudit(
        String slotId,
        String title,
        List<String> alternatives,
        boolean satisfied,
        String satisfiedByCourseCode,
        String mappingBasis,
        String ruleId) {

    public static SlotAudit unsatisfied(String slotId, String title, List<String> alternatives) {
        return new SlotAudit(slotId, title, alternatives, false, null, null, null);
    }
}
