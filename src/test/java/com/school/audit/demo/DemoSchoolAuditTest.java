package com.school.audit.demo;

import com.school.audit.report.AuditReportRenderer;
import com.school.audit.result.AuditResult;
import com.school.audit.result.ModuleAudit;
import com.school.audit.result.ModuleMakeup;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 对 DemoSchool 五个典型案例的端到端行为断言（也是需求场景的可执行规格）。 */
class DemoSchoolAuditTest {

    private static final DemoSchool SCHOOL = DemoSchool.build();
    private static final AuditReportRenderer RENDERER = new AuditReportRenderer();

    private AuditResult audit(String studentId) {
        var c = SCHOOL.cases.stream()
                .filter(x -> x.student().id().equals(studentId)).findFirst().orElseThrow();
        return SCHOOL.auditService.audit(c);
    }

    private ModuleAudit module(AuditResult r, String code) {
        return r.moduleAudits().stream().filter(m -> m.module().code().equals(code)).findFirst().orElseThrow();
    }

    private ModuleMakeup makeup(AuditResult r, String code) {
        return r.makeupPlan().modules().stream()
                .filter(m -> m.moduleCode().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void zhangPerfectStudentGraduates() {
        AuditResult r = audit("S2021001");
        assertTrue(r.graduable(), "完整修读 2021 版方案应毕业");
        assertTrue(r.makeupPlan().isEmpty());
        assertTrue(r.pendingRecognition().isEmpty());
        assertTrue(r.totalGap().isZero());
        // 专业选修修了前 8 门共 21 学分（要求 20），总认定 131（要求 130）
        assertEquals("21", module(r, "MAJ_ELEC").earnedCredits().toString());
    }

    @Test
    void liRetakeBestPolicyPassesRetakenCourseAndPlansMinimumElectives() {
        AuditResult r = audit("S2021002");
        assertFalse(r.graduable(), "专业选修仅 8 学分，缺口 12");

        var cs201 = r.adoptedGrades().stream().filter(g -> g.courseCode().equals("CS201")).findFirst().orElseThrow();
        assertEquals(2, cs201.attemptCount());
        assertEquals(78, cs201.adoptedScore());
        assertTrue(cs201.passed(), "首考 52、重修 78，就高口径通过");

        ModuleAudit elec = module(r, "MAJ_ELEC");
        assertEquals("8", elec.regularEarned().toString());
        assertEquals("12", elec.creditGap().toString());

        ModuleMakeup mm = makeup(r, "MAJ_ELEC");
        assertEquals(4, mm.electivePicks().size(), "缺口12 的最少门数为 4（3门最多11）");
        assertEquals(List.of("CSE502", "CSE504", "CSE506", "CSE510"),
                mm.electivePicks().stream().map(i -> i.courseCode()).toList());
        assertEquals("12", mm.addedCredits().toString());
        assertEquals(4, r.makeupPlan().totalCourseCount());
        assertTrue(r.makeupPlan().feasible());
    }

    @Test
    void wangTransferHasSubstitutionsPendingCourseAnd17CourseMakeup() {
        AuditResult r = audit("S2021003");
        assertFalse(r.graduable());
        assertEquals("PLAN_CS_2021", r.governingPlan().id());
        assertTrue(r.planTrail().stream().anyMatch(e -> "TRANSFER".equals(e.kind())));

        // 8 条已审批替代规则全部落地
        Set<String> ruleIds = r.recognitions().stream()
                .map(x -> x.ruleId()).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        assertEquals(Set.of("R01", "R02", "R03", "R04", "R05", "R06", "R07", "R08"), ruleIds);

        // 未审批的 R99 不采纳，SE399 进待人工认定并双告警
        assertTrue(r.pendingRecognition().stream().anyMatch(u -> u.courseCode().equals("SE399")));
        assertTrue(r.warnings().stream().anyMatch(w -> "RULE_NOT_APPROVED".equals(w.code())));
        assertTrue(r.warnings().stream().anyMatch(w -> "UNRECOGNIZED_COURSE".equals(w.code())));

        // 10 个课程槽未满足
        assertEquals(10, r.missingSlots().size());

        // 学分缺口与补修：PUB 差 4 → GEN107+GEN108；MAJ_ELEC 差 17 → 5 门最优组合
        assertEquals(List.of("GEN107", "GEN108"),
                makeup(r, "PUB").electivePicks().stream().map(i -> i.courseCode()).toList());
        assertEquals(List.of("CSE502", "CSE504", "CSE506", "CSE507", "CSE514"),
                makeup(r, "MAJ_ELEC").electivePicks().stream().map(i -> i.courseCode()).toList());

        int forcedCount = r.makeupPlan().modules().stream()
                .mapToInt(m -> m.forcedItems().size()).sum();
        assertEquals(10, forcedCount);
        assertEquals(17, r.makeupPlan().totalCourseCount());
        assertTrue(r.makeupPlan().feasible());

        // 报告可渲染且包含关键信息
        String report = RENDERER.render(r);
        assertTrue(report.contains("毕业资格审核报告"));
        assertTrue(report.contains("王转专业"));
        assertTrue(report.contains("R08"));
    }

    @Test
    void zhaoMinorIsCappedAtTenCreditsAndNeedsOneMoreCourse() {
        AuditResult r = audit("S2021004");
        assertFalse(r.graduable());

        ModuleAudit elec = module(r, "MAJ_ELEC");
        assertEquals("8", elec.regularEarned().toString());   // 主修选修 4 门 ×2
        assertEquals("10", elec.minorApplied().toString());     // 14 辅修学分封顶抵 10
        assertEquals("18", elec.earnedCredits().toString());
        assertEquals("2", elec.creditGap().toString());
        assertTrue(r.warnings().stream().anyMatch(w -> "MINOR_OFFSET_CAP".equals(w.code())));

        assertEquals(1, r.makeupPlan().totalCourseCount());
        assertEquals("CSE509", r.makeupPlan().allItems().get(0).courseCode());
    }

    @Test
    void sunPlanSwitchAppliesNewPlanAndSwitchRules() {
        AuditResult r = audit("S2020005");
        assertFalse(r.graduable());
        assertEquals("PLAN_CS_2021", r.governingPlan().id());
        assertTrue(r.planTrail().stream().anyMatch(e -> "PLAN_SWITCH".equals(e.kind())));

        Set<String> ruleIds = r.recognitions().stream()
                .map(x -> x.ruleId()).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        assertTrue(ruleIds.containsAll(Set.of("R10", "R11", "R12")));

        // 换方案替代把旧版三门课认到新版对应槽位
        assertTrue(r.recognitions().stream()
                .anyMatch(x -> "R10".equals(x.ruleId()) && x.satisfiedSlotIds().contains("BASIC_CS101")));
        assertTrue(r.recognitions().stream()
                .anyMatch(x -> "R11".equals(x.ruleId()) && x.satisfiedSlotIds().contains("BASIC_CS201")));
        assertTrue(r.recognitions().stream()
                .anyMatch(x -> "R12".equals(x.ruleId()) && x.satisfiedSlotIds().contains("REQ_CS203")));
    }

    @Test
    void allDemoReportsRenderWithoutError() {
        for (var c : SCHOOL.cases) {
            AuditResult r = SCHOOL.auditService.audit(c);
            String report = RENDERER.render(r);
            assertTrue(report.length() > 500);
            assertTrue(report.contains(c.student().name()));
        }
    }
}
