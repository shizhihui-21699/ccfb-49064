package com.school.audit.model;

/** 一次修读记录的类型：正常修读、补考、重修。 */
public enum AttemptKind {

    NORMAL("正常修读"),
    MAKEUP("补考"),
    RETAKE("重修");

    private final String label;

    AttemptKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
