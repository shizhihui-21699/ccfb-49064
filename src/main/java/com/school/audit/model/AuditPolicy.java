package com.school.audit.model;

import java.util.Objects;

/**
 * 一次毕业审核适用的政策口径。所有"口径不明时按学校常见做法拍板"的决定
 * 都集中在这里，默认值即本服务采用的通行做法；教务科可按本校规定覆盖。
 */
public record AuditPolicy(
        RetakePolicy retakePolicy,
        SubstitutionCreditBasis substitutionCreditBasis,
        MinorPolicy minorPolicy,
        boolean autoPublicFamilyRecognition,
        int defaultPassScore) {

    /**
     * 默认口径（拍板）：
     * <ol>
     *   <li>重修就高认定、学分只计一次；</li>
     *   <li>课程替代按目标方案课程学分计；</li>
     *   <li>辅修学分最多抵 10 学分专业选修；</li>
     *   <li>转专业/换方案时，全校统一公共基础课按课程族自动互认（留痕待复核）；</li>
     *   <li>未在课程目录中指定及格线的课程默认 60 分及格。</li>
     * </ol>
     */
    public static AuditPolicy defaults() {
        return new AuditPolicy(
                RetakePolicy.BEST,
                SubstitutionCreditBasis.TARGET_PLAN_COURSE,
                MinorPolicy.standard("MAJ_ELEC"),
                true,
                60);
    }

    public AuditPolicy {
        Objects.requireNonNull(retakePolicy, "retakePolicy");
        Objects.requireNonNull(substitutionCreditBasis, "substitutionCreditBasis");
        if (defaultPassScore < 0 || defaultPassScore > 100) {
            throw new IllegalArgumentException("默认及格线应在 0..100");
        }
    }

    public AuditPolicy withRetakePolicy(RetakePolicy policy) {
        return new AuditPolicy(policy, substitutionCreditBasis, minorPolicy,
                autoPublicFamilyRecognition, defaultPassScore);
    }
}
