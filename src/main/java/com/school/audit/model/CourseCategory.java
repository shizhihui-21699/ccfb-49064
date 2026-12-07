package com.school.audit.model;

/** 课程所属板块/类别，用于方案模块归属与学分池匹配。 */
public enum CourseCategory {

    PUBLIC_BASIC("公共基础课"),
    MAJOR_BASIC("学科基础课"),
    MAJOR_REQUIRED("专业必修课"),
    MAJOR_ELECTIVE("专业选修课"),
    GENERAL_ELECTIVE("通识选修课"),
    PRACTICE("实践环节"),
    THESIS("毕业设计/论文"),
    MINOR("辅修课程"),
    OTHER("其他");

    private final String label;

    CourseCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
