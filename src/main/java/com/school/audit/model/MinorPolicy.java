package com.school.audit.model;

import java.util.Objects;

/**
 * 辅修学分抵扣主修选修模块的政策（学校常见口径拍板）：
 * 辅修合格课程的学分可计入指定选修模块，但最多抵扣 {@code maxOffsetCredits} 学分
 * （常见上限 10 学分），且只能抵选修类模块、不能抵必修课程槽。
 *
 * @param targetModuleCode    抵扣目标模块代码（通常是专业选修模块）
 * @param maxOffsetCredits    辅修学分抵扣上限
 * @param enabled             是否启用辅修抵扣
 */
public record MinorPolicy(
        String targetModuleCode,
        Credits maxOffsetCredits,
        boolean enabled) {

    /** 学校常见默认：辅修最多抵 10 学分专业选修。 */
    public static MinorPolicy standard(String targetModuleCode) {
        return new MinorPolicy(targetModuleCode, Credits.of(10), true);
    }

    public MinorPolicy {
        Objects.requireNonNull(targetModuleCode, "targetModuleCode");
        Objects.requireNonNull(maxOffsetCredits, "maxOffsetCredits");
        if (maxOffsetCredits.compareTo(Credits.ZERO) < 0) {
            throw new IllegalArgumentException("辅修抵扣上限不能为负");
        }
        if (targetModuleCode.isBlank()) {
            throw new IllegalArgumentException("辅修抵扣目标模块不能为空");
        }
    }
}
