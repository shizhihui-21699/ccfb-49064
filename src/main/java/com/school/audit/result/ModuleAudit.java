package com.school.audit.result;

import com.school.audit.model.Credits;
import com.school.audit.model.PlanModule;

import java.util.List;

/**
 * 单个模块的审核结果。
 *
 * @param regularEarned   本模块常规认定学分（不含辅修抵扣）
 * @param minorApplied    辅修学分实际抵扣本模块的学分（已受上限约束）
 * @param earnedCredits   合计已得学分 = regularEarned + minorApplied
 * @param creditGap       学分缺口（0 表示学分达标）
 */
public record ModuleAudit(
        PlanModule module,
        Credits requiredCredits,
        Credits regularEarned,
        Credits minorApplied,
        Credits earnedCredits,
        Credits creditGap,
        List<SlotAudit> slots) {

    public ModuleAudit {
        slots = slots == null ? List.of() : List.copyOf(slots);
    }

    /** 模块通过 = 学分达标且所有课程槽（必修/限选）均已满足。 */
    public boolean satisfied() {
        return creditGap.isZero() && slots.stream().allMatch(SlotAudit::satisfied);
    }

    public List<SlotAudit> missingSlots() {
        return slots.stream().filter(s -> !s.satisfied()).toList();
    }
}
