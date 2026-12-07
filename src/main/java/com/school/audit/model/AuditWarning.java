package com.school.audit.model;

/**
 * 审核过程中的告警/提示。不改变毕业判定的硬条件，但必须在报告中留痕，
 * 供教务科复核口径不明或数据异常之处。
 *
 * @param level   INFO 普通提示 / WARNING 需关注 / REVIEW 需人工认定或复核
 * @param code    机器可读代码
 * @param message 说明
 */
public record AuditWarning(Level level, String code, String message) {

    public enum Level { INFO, WARNING, REVIEW }

    public static AuditWarning info(String code, String message) {
        return new AuditWarning(Level.INFO, code, message);
    }

    public static AuditWarning warning(String code, String message) {
        return new AuditWarning(Level.WARNING, code, message);
    }

    public static AuditWarning review(String code, String message) {
        return new AuditWarning(Level.REVIEW, code, message);
    }
}
