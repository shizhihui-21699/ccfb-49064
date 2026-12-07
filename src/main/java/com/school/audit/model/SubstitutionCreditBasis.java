package com.school.audit.model;

/**
 * 课程替代（旧课顶替新课）时，计入模块/总学分的学分取值口径。
 *
 * <p>默认 {@link #TARGET_PLAN_COURSE}：替代认定是"以旧课顶方案里的这门课"，
 * 学分按培养方案中被替代的目标课程学分统计，审核口径与方案保持一致；
 * 若学校规定按学生实际修读学分认定，使用 {@link #ACTUAL_EARNED}。
 * 规则上显式给出 {@code recognizedCredits} 时优先级最高。</p>
 */
public enum SubstitutionCreditBasis {

    TARGET_PLAN_COURSE("按被替代的方案课程学分计"),
    ACTUAL_EARNED("按学生实际修读课程学分计");

    private final String label;

    SubstitutionCreditBasis(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
