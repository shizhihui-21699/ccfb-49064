package com.school.audit.engine;

import com.school.audit.model.Credits;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinCreditCoverSolverTest {

    private static MakeupCourseOption opt(String code, double credits) {
        return new MakeupCourseOption(code, code + "课", Credits.of(credits));
    }

    /** 李重修案例的候选权重与缺口 12：最优为 4 门 3 学分，且字典序决胜选中 502/504/506/510。 */
    @Test
    void findsMinimumCourseCountAndDeterministicTieBreak() {
        List<MakeupCourseOption> options = List.of(
                opt("CSE502", 3), opt("CSE504", 3), opt("CSE506", 3), opt("CSE507", 4),
                opt("CSE509", 2), opt("CSE510", 3), opt("CSE511", 2), opt("CSE512", 2),
                opt("CSE513", 3), opt("CSE514", 4));

        MinCreditCoverSolver.CoverResult result =
                new MinCreditCoverSolver(options, Credits.of(12)).solve();

        assertTrue(result.feasible());
        assertEquals(4, result.pickedIndices().size(), "缺口12，3门最多 4+4+3=11，故最少4门");
        List<String> codes = result.pickedIndices().stream()
                .map(i -> options.get(i).code()).toList();
        assertEquals(List.of("CSE502", "CSE504", "CSE506", "CSE510"), codes);
        assertEquals(Credits.of(12), result.totalCredits());
    }

    @Test
    void zeroGapNeedsNoCourses() {
        var result = new MinCreditCoverSolver(List.of(opt("E1", 2)), Credits.ZERO).solve();
        assertTrue(result.feasible());
        assertTrue(result.pickedIndices().isEmpty());
    }

    @Test
    void reportsInfeasibleWhenAllCoursesStillShort() {
        var result = new MinCreditCoverSolver(
                List.of(opt("E1", 2), opt("E2", 3)), Credits.of(10)).solve();
        assertFalse(result.feasible());
        assertEquals(2, result.pickedIndices().size(), "不可行时返回全部候选作为最大努力建议");
    }

    @Test
    void emptyCandidateSetWithPositiveGapIsInfeasible() {
        var result = new MinCreditCoverSolver(List.of(), Credits.of(6)).solve();
        assertFalse(result.feasible());
        assertTrue(result.pickedIndices().isEmpty());
    }

    /**
     * 随机小实例与暴力枚举所有子集对拍：求解器给出的门数必须等于全局最优，
     * 且所选集合确实覆盖缺口；含 0.5 学分权重以验证缩放。
     */
    @Test
    void matchesBruteForceOptimumOnRandomInstances() {
        Random random = new Random(20260608L);
        for (int round = 0; round < 300; round++) {
            int n = random.nextInt(0, 13);
            List<MakeupCourseOption> options = new ArrayList<>();
            boolean half = random.nextBoolean();
            for (int i = 0; i < n; i++) {
                double credits = half
                        ? (random.nextInt(1, 9) * 0.5)   // 0.5 .. 4.0
                        : random.nextInt(1, 6);           // 1 .. 5
                options.add(opt(String.format("C%02d", i), credits));
            }
            Credits need = Credits.of(half ? (random.nextInt(1, 40) * 0.5) : random.nextInt(1, 26));

            MinCreditCoverSolver.CoverResult solved =
                    new MinCreditCoverSolver(options, need).solve();
            int bruteMin = bruteForceMinCount(options, need);

            if (bruteMin == Integer.MAX_VALUE) {
                assertFalse(solved.feasible(), "第" + round + "轮：暴力无解，求解器也应判不可行");
            } else {
                assertTrue(solved.feasible(), "第" + round + "轮：暴力有解");
                assertEquals(bruteMin, solved.pickedIndices().size(),
                        "第" + round + "轮：门数不是最少；need=" + need + " options=" + options);
                Credits pickedSum = solved.pickedIndices().stream()
                        .map(i -> options.get(i).credits())
                        .reduce(Credits.ZERO, Credits::add);
                assertTrue(pickedSum.atLeast(need), "第" + round + "轮：所选学分未覆盖缺口");
            }
        }
    }

    /** 枚举全部子集，返回覆盖 need 的最小课程数；无解返回 MAX_VALUE。 */
    private int bruteForceMinCount(List<MakeupCourseOption> options, Credits need) {
        int n = options.size();
        int best = Integer.MAX_VALUE;
        for (int mask = 0; mask < (1 << n); mask++) {
            Credits sum = Credits.ZERO;
            int count = 0;
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) != 0) {
                    sum = sum.add(options.get(i).credits());
                    count++;
                }
            }
            if (sum.atLeast(need)) {
                best = Math.min(best, count);
            }
        }
        return best;
    }
}
