package com.school.audit.catalog;

import com.school.audit.model.TrainingPlan;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 培养方案仓库。方案按"专业 + 入学年份"组织版本。
 */
public final class PlanRepository {

    private final Map<String, TrainingPlan> byId = new HashMap<>();
    /** key = majorCode + '#' + cohortYear。 */
    private final Map<String, TrainingPlan> exactByMajorCohort = new HashMap<>();
    /** majorCode → 该专业全部方案（按 cohortYear 升序）。 */
    private final Map<String, List<TrainingPlan>> byMajor = new HashMap<>();

    public PlanRepository(List<TrainingPlan> plans) {
        for (TrainingPlan plan : plans) {
            if (byId.put(plan.id(), plan) != null) {
                throw new IllegalArgumentException("培养方案 id 重复: " + plan.id());
            }
            String exactKey = key(plan.majorCode(), plan.cohortYear());
            if (exactByMajorCohort.put(exactKey, plan) != null) {
                throw new IllegalArgumentException(
                        "同一专业同入学年份存在多个方案: " + exactKey);
            }
            byMajor.computeIfAbsent(plan.majorCode(), k -> new java.util.ArrayList<>()).add(plan);
        }
        byMajor.values().forEach(list ->
                list.sort(Comparator.comparingInt(TrainingPlan::cohortYear)));
    }

    public TrainingPlan requireById(String planId) {
        TrainingPlan plan = byId.get(planId);
        if (plan == null) {
            throw new IllegalArgumentException("培养方案不存在: " + planId);
        }
        return plan;
    }

    public Optional<TrainingPlan> findById(String planId) {
        return Optional.ofNullable(byId.get(planId));
    }

    /** 精确匹配 专业 + 入学年份 版本。 */
    public Optional<TrainingPlan> findByMajorAndCohort(String majorCode, int enrollYear) {
        return Optional.ofNullable(exactByMajorCohort.get(key(majorCode, enrollYear)));
    }

    /**
     * 按入学年份寻找适用版本：先精确匹配；缺失时取该专业
     * {@code cohortYear <= enrollYear} 的最近版本（"就旧不就新"，
     * 保护学生按入学时预期执行的方案），并标记 fallback。
     */
    public PlanLookup findApplicable(String majorCode, int enrollYear) {
        TrainingPlan exact = exactByMajorCohort.get(key(majorCode, enrollYear));
        if (exact != null) {
            return new PlanLookup(exact, false);
        }
        List<TrainingPlan> versions = byMajor.getOrDefault(majorCode, List.of());
        TrainingPlan nearestEarlier = null;
        for (TrainingPlan p : versions) {
            if (p.cohortYear() <= enrollYear) {
                nearestEarlier = p; // 已按年份升序，循环结束即最近
            } else {
                break;
            }
        }
        if (nearestEarlier != null) {
            return new PlanLookup(nearestEarlier, true);
        }
        return PlanLookup.empty();
    }

    private static String key(String majorCode, int cohortYear) {
        return majorCode + "#" + cohortYear;
    }

    /** 版本查找结果；{@code plan} 为空表示该专业没有任何可用方案。 */
    public record PlanLookup(TrainingPlan plan, boolean fallbackUsed) {
        static PlanLookup empty() {
            return new PlanLookup(null, false);
        }

        public boolean found() {
            return plan != null;
        }
    }
}
