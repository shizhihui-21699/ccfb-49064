package com.school.audit.model;

/**
 * 课程替代认定规则（新旧方案对照 / 转专业课程衔接）。
 *
 * <p>两种形态：</p>
 * <ul>
 *   <li><b>课程顶替课程</b>：{@code targetCourseCode} 非空，学生已修的
 *       {@code sourceCourseCode} 经认定顶替现行方案中的 {@code targetCourseCode}
 *       （满足该课程槽）；</li>
 *   <li><b>课程认定学分</b>：{@code targetCourseCode} 为空、{@code targetModuleCode} 非空，
 *       已修课程不对应具体方案课程，而是把学分认定进指定模块（如旧专业选修课
 *       认定为新专业选修学分）。</li>
 * </ul>
 *
 * @param recognizedCredits 认定时计入学分；为 {@code null} 时：课程顶替按审核政策
 *                          取目标课程学分或源课程学分，学分认定取源课程学分
 * @param appliesToPlanId   规则适用的现行方案 id；{@code null}/空白表示对所有方案生效
 * @param approved          是否有正式审批依据；未审批规则不参与认定，只产生告警
 */
public record SubstitutionRule(
        String id,
        String sourceCourseCode,
        String targetCourseCode,
        String targetModuleCode,
        Credits recognizedCredits,
        String appliesToPlanId,
        boolean approved,
        String note) {

    public SubstitutionRule(String id, String sourceCourseCode, String targetCourseCode,
                            String targetModuleCode, Credits recognizedCredits,
                            String appliesToPlanId, boolean approved) {
        this(id, sourceCourseCode, targetCourseCode, targetModuleCode,
                recognizedCredits, appliesToPlanId, approved, null);
    }

    public SubstitutionRule {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("替代规则 id 不能为空");
        }
        if (sourceCourseCode == null || sourceCourseCode.isBlank()) {
            throw new IllegalArgumentException("源课程代码不能为空");
        }
        boolean courseSub = targetCourseCode != null && !targetCourseCode.isBlank();
        boolean groupCredit = targetModuleCode != null && !targetModuleCode.isBlank();
        if (!courseSub && !groupCredit) {
            throw new IllegalArgumentException(
                    "替代规则 " + id + " 必须指定 targetCourseCode 或 targetModuleCode 之一");
        }
    }

    /** 课程顶替课程形态。 */
    public boolean isCourseSubstitution() {
        return targetCourseCode != null && !targetCourseCode.isBlank();
    }
}
