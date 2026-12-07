package com.school.audit.model;

import java.util.List;
import java.util.Objects;

/**
 * 培养方案中的一个课程模块（课程平台），如公共基础平台、专业核心模块、
 * 专业选修模块、实践环节、毕业设计等。
 *
 * @param requiredCredits 该模块要求取得的最低学分（模块内课程槽学分 + 学分池累计
 *                        共同构成已得学分；课程槽是否通过另行逐槽判定）
 * @param slots           模块内必须通过的课程槽（必修/限选其一）
 * @param pools           模块内可累计学分的选修池
 */
public record PlanModule(
        String code,
        String name,
        ModuleKind kind,
        Credits requiredCredits,
        List<CourseSlot> slots,
        List<ElectivePool> pools) {

    public enum ModuleKind {
        PUBLIC,
        MAJOR_BASIC,
        MAJOR_REQUIRED,
        ELECTIVE,
        GENERAL,
        PRACTICE,
        THESIS,
        OTHER
    }

    public PlanModule {
        Objects.requireNonNull(code, "moduleCode");
        Objects.requireNonNull(name, "moduleName");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(requiredCredits, "requiredCredits");
        slots = slots == null ? List.of() : List.copyOf(slots);
        pools = pools == null ? List.of() : List.copyOf(pools);
        for (CourseSlot slot : slots) {
            if (!slot.moduleCode().equals(code)) {
                throw new IllegalArgumentException(
                        "课程槽 " + slot.id() + " 的 moduleCode=" + slot.moduleCode()
                                + " 与所属模块 " + code + " 不一致");
            }
        }
        for (ElectivePool pool : pools) {
            if (!pool.moduleCode().equals(code)) {
                throw new IllegalArgumentException(
                        "学分池 " + pool.id() + " 的 moduleCode=" + pool.moduleCode()
                                + " 与所属模块 " + code + " 不一致");
            }
        }
    }

    public PlanModule(String code, String name, ModuleKind kind, Credits requiredCredits) {
        this(code, name, kind, requiredCredits, List.of(), List.of());
    }

    public PlanModule withSlotsAndPools(List<CourseSlot> slots, List<ElectivePool> pools) {
        return new PlanModule(code, name, kind, requiredCredits, slots, pools);
    }
}
