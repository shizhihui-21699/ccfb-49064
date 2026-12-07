package com.school.audit.engine;

import com.school.audit.model.Credits;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 最少门数学分覆盖求解器（精确）。
 *
 * <p>问题：给定若干候选课程（各有学分权重）和学分缺口 {@code need}，
 * 选一个子集使总学分 ≥ need，且<b>课程门数最少</b>；门数相同时依次按
 * "超出学分最少 → 课程代码字典序最小"决胜，保证结果唯一可复现。</p>
 *
 * <p>实现：把学分按公共小数位缩成整数单位后，用记忆化递归
 * {@code best(i, remaining)}（从第 i 门起覆盖剩余学分），状态数
 * O(n × needUnits)。候选规模（每模块十几门、缺口几十学分）下瞬间完成。
 * 这是该组合问题的精确解，不是贪心近似。</p>
 */
final class MinCreditCoverSolver {

    private final List<MakeupCourseOption> options;
    private final long[] weights;
    private final long needUnits;
    private final int scale;
    private final Map<Key, Solution> memo = new HashMap<>();

    MinCreditCoverSolver(List<MakeupCourseOption> options, Credits need) {
        this.options = List.copyOf(options);
        List<Credits> scaleValues = new ArrayList<>(this.options.stream()
                .map(MakeupCourseOption::credits).toList());
        scaleValues.add(need);
        this.scale = Credits.commonScale(scaleValues);
        this.weights = this.options.stream()
                .mapToLong(o -> o.credits().toUnits(scale)).toArray();
        this.needUnits = need.toUnits(scale);
    }

    CoverResult solve() {
        if (needUnits <= 0) {
            return new CoverResult(true, List.of(), Credits.ZERO);
        }
        if (options.isEmpty()) {
            // 有缺口但没有任何候选课程：不可行
            return new CoverResult(false, List.of(), Credits.ZERO);
        }
        Solution solution = best(0, needUnits);
        if (!solution.feasible) {
            // 所有候选加起来仍不够：返回全部候选作为最大努力建议，由上层标记不可行
            List<Integer> all = new ArrayList<>();
            long total = 0;
            for (int i = 0; i < options.size(); i++) {
                all.add(i);
                total += weights[i];
            }
            return new CoverResult(false, List.copyOf(all), Credits.fromUnits(total, scale));
        }
        return new CoverResult(true, solution.picks, Credits.fromUnits(solution.units, scale));
    }

    private Solution best(int i, long remaining) {
        if (remaining <= 0) {
            return Solution.EMPTY;
        }
        if (i == options.size()) {
            return Solution.INFEASIBLE;
        }
        Key key = new Key(i, remaining);
        Solution cached = memo.get(key);
        if (cached != null) {
            return cached;
        }

        Solution skip = best(i + 1, remaining);
        long nextRemaining = Math.max(0L, remaining - weights[i]);
        Solution take = best(i + 1, nextRemaining).withItem(i, weights[i]);

        Solution chosen = better(skip, take);
        memo.put(key, chosen);
        return chosen;
    }

    /** 最优解比较：可行性 → 门数少 → 总学分少（超额少）→ 下标序列字典序小。 */
    private Solution better(Solution a, Solution b) {
        if (a.feasible != b.feasible) {
            return a.feasible ? a : b;
        }
        if (!a.feasible) {
            return a;
        }
        int countCompare = Integer.compare(a.picks.size(), b.picks.size());
        if (countCompare != 0) {
            return countCompare < 0 ? a : b;
        }
        int unitsCompare = Long.compare(a.units, b.units);
        if (unitsCompare != 0) {
            return unitsCompare < 0 ? a : b;
        }
        for (int k = 0; k < a.picks.size(); k++) {
            int indexCompare = Integer.compare(a.picks.get(k), b.picks.get(k));
            if (indexCompare != 0) {
                return indexCompare < 0 ? a : b;
            }
        }
        return a;
    }

    private record Key(int index, long remaining) {
    }

    /** 一个子问题的最优选择；picks 为升序候选下标。 */
    private static final class Solution {
        static final Solution EMPTY = new Solution(List.of(), 0L, true);
        static final Solution INFEASIBLE = new Solution(List.of(), 0L, false);

        final List<Integer> picks;
        final long units;
        final boolean feasible;

        Solution(List<Integer> picks, long units, boolean feasible) {
            this.picks = List.copyOf(picks);
            this.units = units;
            this.feasible = feasible;
        }

        Solution withItem(int index, long weight) {
            List<Integer> next = new ArrayList<>(picks);
            next.add(0, index); // 后缀下标均大于 index，保持升序
            return new Solution(next, units + weight, feasible);
        }
    }

    /** 求解结果。 */
    record CoverResult(boolean feasible, List<Integer> pickedIndices, Credits totalCredits) {
    }
}
