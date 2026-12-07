package com.school.audit.model;

import java.util.List;
import java.util.Objects;

/**
 * 一次毕业审核的完整输入包：学生、成绩单、转专业记录、换方案记录、替代规则。
 * 培养方案与课程目录由 {@code AuditService} 持有的主数据仓库提供。
 */
public record StudentCase(
        Student student,
        StudentTranscript transcript,
        List<TransferRecord> transfers,
        List<PlanSwitchRecord> planSwitches,
        List<SubstitutionRule> substitutionRules) {

    public StudentCase {
        Objects.requireNonNull(student, "student");
        Objects.requireNonNull(transcript, "transcript");
        transfers = transfers == null ? List.of() : List.copyOf(transfers);
        planSwitches = planSwitches == null ? List.of() : List.copyOf(planSwitches);
        substitutionRules = substitutionRules == null ? List.of() : List.copyOf(substitutionRules);
    }

    public StudentCase(Student student, StudentTranscript transcript) {
        this(student, transcript, List.of(), List.of(), List.of());
    }
}
