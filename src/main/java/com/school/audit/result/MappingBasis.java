package com.school.audit.result;

/** 课程被认定到方案中的依据。 */
public enum MappingBasis {

    DIRECT_CODE("课程代码直接对应方案课程"),
    POOL_MATCH("按学分池资格（代码/类别）计入模块"),
    SUBSTITUTION_RULE("按正式课程替代规则认定"),
    PUBLIC_FAMILY_AUTO("公共基础课按课程族自动互认（待复核）"),
    MINOR_OFFSET("辅修学分抵扣选修模块");

    private final String label;

    MappingBasis(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
