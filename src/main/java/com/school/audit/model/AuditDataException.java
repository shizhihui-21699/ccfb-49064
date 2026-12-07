package com.school.audit.model;

/** 审核主数据缺失等不可恢复的配置/数据错误（区别于"学生不满足毕业条件"）。 */
public class AuditDataException extends RuntimeException {

    public AuditDataException(String message) {
        super(message);
    }

    public AuditDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
