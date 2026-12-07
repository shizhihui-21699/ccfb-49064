package com.school.audit.result;

import com.school.audit.model.Credits;

import java.util.List;

/**
 * 单个模块的补修方案：未满足课程槽必须修读的课程（forced）+
 * 为补齐学分缺口而选出的<b>门数最少</b>选修课组合（electivePicks）。
 *
 * @param currentGap      审核时点该模块的学分缺口
 * @param forcedItems     缺失课程槽对应的必修复修课程（每槽选一门学分最有利的备选）
 * @param electivePicks   最少门数学分凑法
 * @param addedCredits    本方案合计可增加的认定学分
 * @param projectedGap    修完建议课程后仍存在的学分缺口（0 表示补齐）
 * @param feasible        候选课程是否足以补齐缺口
 */
public record ModuleMakeup(
        String moduleCode,
        String moduleName,
        Credits currentGap,
        List<MakeupItem> forcedItems,
        List<MakeupItem> electivePicks,
        Credits addedCredits,
        Credits projectedGap,
        boolean feasible) {

    public ModuleMakeup {
        forcedItems = forcedItems == null ? List.of() : List.copyOf(forcedItems);
        electivePicks = electivePicks == null ? List.of() : List.copyOf(electivePicks);
    }

    public int courseCount() {
        return forcedItems.size() + electivePicks.size();
    }

    public List<MakeupItem> allItems() {
        return java.util.stream.Stream.concat(forcedItems.stream(), electivePicks.stream()).toList();
    }
}
