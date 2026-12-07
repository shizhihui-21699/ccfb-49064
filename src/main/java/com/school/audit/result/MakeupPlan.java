package com.school.audit.result;

import java.util.List;

/**
 * 整份补修计划（跨模块汇总）。每个有缺口的模块给出一个
 * "必修槽 + 最少门数凑学分"的局部最优方案；各模块候选课程互不重叠时，
 * 合计门数即全局最少门数。
 */
public record MakeupPlan(
        List<ModuleMakeup> modules,
        int totalCourseCount,
        boolean feasible) {

    public MakeupPlan {
        modules = modules == null ? List.of() : List.copyOf(modules);
    }

    public static MakeupPlan none() {
        return new MakeupPlan(List.of(), 0, true);
    }

    public List<MakeupItem> allItems() {
        return modules.stream().flatMap(m -> m.allItems().stream()).toList();
    }

    public boolean isEmpty() {
        return modules.isEmpty();
    }
}
