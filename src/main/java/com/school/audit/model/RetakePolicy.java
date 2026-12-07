package com.school.audit.model;

/**
 * 重修/多次修读成绩的采纳口径。
 *
 * <p>学校常见做法（本服务默认 {@link #BEST}）：毕业资格审核只关心课程是否合格、
 * 学分是否取得，同一课程多次修读学分只计一次，按历次最高成绩认定通过；
 * 若教务科规定"重修成绩覆盖原成绩、以最后一次为准"，可切换 {@link #LAST}。</p>
 */
public enum RetakePolicy {

    BEST("就高认定", "同一课程多次修读，学分只计一次；取历次最高成绩，有一次及格即认定通过"),
    LAST("末次认定", "以最后一次修读成绩为准；末次不及格则该课程不认定通过");

    private final String label;
    private final String description;

    RetakePolicy(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}
