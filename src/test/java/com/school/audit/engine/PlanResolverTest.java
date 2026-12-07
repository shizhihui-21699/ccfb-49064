package com.school.audit.engine;

import com.school.audit.catalog.PlanRepository;
import com.school.audit.model.PlanSwitchRecord;
import com.school.audit.model.PlanTrailEvent;
import com.school.audit.model.Student;
import com.school.audit.model.TransferRecord;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanResolverTest {

    private final PlanResolver resolver = new PlanResolver(
            new PlanRepository(List.of(
                    TestFixtures.csPlan2021(),
                    TestFixtures.csPlan2020(),
                    TestFixtures.sePlan2021())));

    private Student student(String id, int year, String major) {
        return new Student(id, "测试生", year, major);
    }

    @Test
    void exactCohortVersionIsSelectedByEnrollYear() {
        ResolvedPlan rp = resolver.resolve(student("S1", 2021, "CS"), List.of(), List.of());
        assertEquals(TestFixtures.PLAN_CS_2021, rp.governingPlan().id());
        assertEquals("INITIAL", rp.trail().get(0).kind());
    }

    @Test
    void missingExactVersionFallsBackToNearestEarlierVersionWithWarning() {
        // 仓库里 CS 只有 2020 版，2021 级学生按"就旧"口径用 2020 版
        PlanResolver onlyOld = new PlanResolver(new PlanRepository(List.of(TestFixtures.csPlan2020())));
        ResolvedPlan rp = onlyOld.resolve(student("S2", 2021, "CS"), List.of(), List.of());
        assertEquals(TestFixtures.PLAN_CS_2020, rp.governingPlan().id());
        assertTrue(rp.warnings().stream().anyMatch(w -> w.code().equals("PLAN_VERSION_FALLBACK")));
        assertTrue(rp.trail().stream().anyMatch(e -> "VERSION_FALLBACK".equals(e.kind())));
    }

    @Test
    void approvedTransferUsesTargetMajorSameCohortPlan() {
        TransferRecord transfer = new TransferRecord("T1", "S3", "SE", "CS",
                "2022-2023-1", 1, true);
        ResolvedPlan rp = resolver.resolve(student("S3", 2021, "SE"), List.of(transfer), List.of());
        assertEquals(TestFixtures.PLAN_CS_2021, rp.governingPlan().id());
        assertTrue(rp.trail().stream().anyMatch(e -> "TRANSFER".equals(e.kind())));
        // 轨迹第一站是 SE 2021 入学方案（INITIAL 事件的 toPlanId 即入学方案）
        assertEquals(TestFixtures.PLAN_SE_2021, rp.trail().get(0).toPlanId());
        // 转专业事件记录了从 SE 方案到 CS 方案
        PlanTrailEvent transferEvent = rp.trail().stream()
                .filter(e -> "TRANSFER".equals(e.kind())).findFirst().orElseThrow();
        assertEquals(TestFixtures.PLAN_SE_2021, transferEvent.fromPlanId());
        assertEquals(TestFixtures.PLAN_CS_2021, transferEvent.toPlanId());
    }

    @Test
    void unapprovedTransferDoesNotChangePlan() {
        TransferRecord transfer = new TransferRecord("T2", "S4", "SE", "CS",
                "2022-2023-1", 1, false);
        ResolvedPlan rp = resolver.resolve(student("S4", 2021, "SE"), List.of(transfer), List.of());
        assertEquals(TestFixtures.PLAN_SE_2021, rp.governingPlan().id());
        assertTrue(rp.warnings().stream().anyMatch(w -> w.code().equals("TRANSFER_NOT_APPROVED")));
    }

    @Test
    void approvedPlanSwitchOverridesEverything() {
        PlanSwitchRecord sw = new PlanSwitchRecord("SW1", "S5",
                TestFixtures.PLAN_CS_2020, TestFixtures.PLAN_CS_2021,
                "2022-2023-1", 1, true, "修订切换");
        ResolvedPlan rp = resolver.resolve(student("S5", 2020, "CS"), List.of(), List.of(sw));
        assertEquals(TestFixtures.PLAN_CS_2021, rp.governingPlan().id());
        PlanTrailEvent last = rp.trail().get(rp.trail().size() - 1);
        assertEquals("PLAN_SWITCH", last.kind());
        assertEquals(TestFixtures.PLAN_CS_2020, last.fromPlanId());
        assertEquals(TestFixtures.PLAN_CS_2021, last.toPlanId());
    }

    @Test
    void transferThenSwitchChainIsAppliedInOrder() {
        TransferRecord transfer = new TransferRecord("T3", "S6", "SE", "CS",
                "2022-2023-1", 1, true);
        // 换方案到 2020 旧版（模拟学生主动选旧版执行，显式记录优先）
        PlanSwitchRecord sw = new PlanSwitchRecord("SW2", "S6",
                TestFixtures.PLAN_CS_2021, TestFixtures.PLAN_CS_2020,
                "2023-2024-1", 1, true, "选择旧版");
        ResolvedPlan rp = resolver.resolve(student("S6", 2021, "SE"),
                List.of(transfer), List.of(sw));
        assertEquals(TestFixtures.PLAN_CS_2020, rp.governingPlan().id());
        assertEquals(3, rp.trail().size(), "INITIAL + TRANSFER + PLAN_SWITCH");
    }
}
