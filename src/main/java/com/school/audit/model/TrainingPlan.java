package com.school.audit.model;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 一版培养方案。培养方案按"专业 + 入学年份（cohortYear）"分版本，
 * 例如 {@code PLAN_CS_2021} 是计算机科学与技术专业 2021 级方案。
 *
 * @param id           方案唯一 id（替代规则、换方案记录都引用它）
 * @param majorCode    专业代码
 * @param majorName    专业名称
 * @param versionLabel 版本标签，如 "2021版"
 * @param cohortYear   适用的入学年份
 * @param totalCredits 毕业总学分要求
 * @param modules      模块列表
 */
public record TrainingPlan(
        String id,
        String majorCode,
        String majorName,
        String versionLabel,
        int cohortYear,
        Credits totalCredits,
        List<PlanModule> modules) {

    public TrainingPlan {
        Objects.requireNonNull(id, "planId");
        Objects.requireNonNull(majorCode, "majorCode");
        Objects.requireNonNull(majorName, "majorName");
        Objects.requireNonNull(versionLabel, "versionLabel");
        Objects.requireNonNull(totalCredits, "totalCredits");
        modules = modules == null ? List.of() : List.copyOf(modules);
        if (modules.isEmpty()) {
            throw new IllegalArgumentException("培养方案 " + id + " 至少包含一个模块");
        }
    }

    public Optional<PlanModule> module(String code) {
        return modules.stream().filter(m -> m.code().equals(code)).findFirst();
    }

    public PlanModule requireModule(String code) {
        return module(code).orElseThrow(() ->
                new IllegalArgumentException("方案 " + id + " 中不存在模块 " + code));
    }

    /** 各模块学分要求之和（正常情况下应等于 totalCredits）。 */
    public Credits sumOfModuleRequiredCredits() {
        return modules.stream()
                .map(PlanModule::requiredCredits)
                .reduce(Credits.ZERO, Credits::add);
    }

    public List<CourseSlot> allSlots() {
        return modules.stream().flatMap(m -> m.slots().stream()).toList();
    }

    public String displayName() {
        return majorName + " " + versionLabel + "（" + cohortYear + "级，" + id + "）";
    }
}
