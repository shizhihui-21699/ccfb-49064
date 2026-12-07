package com.school.audit.engine;

import com.school.audit.catalog.CourseCatalog;
import com.school.audit.catalog.PlanRepository;
import com.school.audit.model.AuditPolicy;
import com.school.audit.model.AttemptKind;
import com.school.audit.model.Credits;
import com.school.audit.model.GradeAttempt;
import com.school.audit.model.MinorPolicy;
import com.school.audit.model.RetakePolicy;
import com.school.audit.model.Student;
import com.school.audit.model.StudentCase;
import com.school.audit.model.StudentTranscript;
import com.school.audit.model.SubstitutionCreditBasis;
import com.school.audit.model.SubstitutionRule;
import com.school.audit.model.TransferRecord;
import com.school.audit.result.AuditResult;
import com.school.audit.result.CourseRecognition;
import com.school.audit.result.MakeupItem;
import com.school.audit.result.ModuleAudit;
import com.school.audit.result.ModuleMakeup;
import com.school.audit.result.MappingBasis;
import com.school.audit.result.UnrecognizedCourse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditServiceTest {

    private CourseCatalog catalog;
    private AuditService service;

    @BeforeEach
    void setUp() {
        catalog = TestFixtures.catalog();
        PlanRepository repository = new PlanRepository(List.of(
                TestFixtures.csPlan2021(), TestFixtures.csPlan2020(), TestFixtures.sePlan2021()));
        service = new AuditService(catalog, repository);
    }

    private static GradeAttempt g(String code, int score) {
        return new GradeAttempt(code, "2022-2023-1", 1, score);
    }

    private static Student student(String id, String major) {
        return new Student(id, id, 2021, major);
    }

    private AuditResult audit(StudentCase c) {
        return service.audit(c, AuditPolicy.defaults());
    }

    private ModuleAudit byModule(AuditResult r, String code) {
        return r.moduleAudits().stream().filter(m -> m.module().code().equals(code)).findFirst().orElseThrow();
    }

    private ModuleMakeup makeupFor(AuditResult r, String moduleCode) {
        return r.makeupPlan().modules().stream()
                .filter(m -> m.moduleCode().equals(moduleCode)).findFirst().orElseThrow();
    }

    @Test
    void happyPathAllRequirementsMetGraduatesWithoutMakeup() {
        StudentCase c = new StudentCase(student("H1", "CS"),
                new StudentTranscript("H1", List.of(g("A", 80), g("B", 90), g("MATH1", 85),
                        g("E1", 80), g("E2", 80), g("E4", 80))));
        AuditResult r = audit(c);

        assertTrue(r.graduable(), "全部槽位与学分满足应准予毕业：" + r.warnings());
        assertTrue(r.makeupPlan().isEmpty());
        assertEquals(Credits.of(19), r.totalEarned());
        assertTrue(r.totalGap().isZero());
        assertEquals(Credits.of(7), byModule(r, "REQ").earnedCredits());
        assertEquals(Credits.of(7), byModule(r, "ELEC").earnedCredits());
    }

    @Test
    void retakePolicyChoiceCanFlipGraduationVerdict() {
        List<GradeAttempt> attempts = List.of(
                new GradeAttempt("A", "2021-2022-1", 1, 72, AttemptKind.NORMAL),
                new GradeAttempt("A", "2022-2023-1", 2, 55, AttemptKind.RETAKE),
                g("B", 90), g("MATH1", 85), g("E1", 80), g("E2", 80), g("E4", 80));
        StudentCase c = new StudentCase(student("R1", "CS"), new StudentTranscript("R1", attempts));

        // 默认就高：第一次 72 合格记录仍在 → 通过，准予毕业
        AuditResult best = service.audit(c, AuditPolicy.defaults());
        assertTrue(best.graduable());
        assertEquals(72, best.adoptedGrades().stream()
                .filter(x -> x.courseCode().equals("A")).findFirst().orElseThrow().adoptedScore());

        // 末次口径：重修 55 覆盖 → A 不通过，不能毕业，补修计划强制推荐 A
        AuditResult last = service.audit(c, AuditPolicy.defaults().withRetakePolicy(RetakePolicy.LAST));
        assertFalse(last.graduable());
        assertEquals(1, last.makeupPlan().totalCourseCount());
        assertEquals("A", last.makeupPlan().allItems().get(0).courseCode());
        assertTrue(last.makeupPlan().allItems().get(0).forced());
    }

    @Test
    void transferAppliesSubstitutionFamilyRecognitionAndRoutesUnknownToPending() {
        StudentCase c = new StudentCase(
                student("T1", "SE"),
                new StudentTranscript("T1", List.of(g("O1", 88), g("OLDMATH", 76), g("WEIRD", 65))),
                List.of(new TransferRecord("T001", "T1", "SE", "CS", "2022-2023-1", 1, true)),
                List.of(),
                List.of(new SubstitutionRule("TR1", "O1", "A", null, null,
                        TestFixtures.PLAN_CS_2021, true, "转专业课程对照")));

        AuditResult r = audit(c);

        assertEquals(TestFixtures.PLAN_CS_2021, r.governingPlan().id());
        assertTrue(r.planTrail().stream().anyMatch(e -> "TRANSFER".equals(e.kind())));

        // 显式替代规则：O1 → A，满足 S_A，按目标课程计 4 学分
        CourseRecognition o1 = r.recognitions().stream()
                .filter(x -> x.sourceCourseCode().equals("O1")).findFirst().orElseThrow();
        assertEquals(MappingBasis.SUBSTITUTION_RULE, o1.basis());
        assertEquals("TR1", o1.ruleId());
        assertTrue(o1.satisfiedSlotIds().contains("S_A"));
        assertEquals(Credits.of(4), o1.countedCredits());
        assertEquals("REQ", o1.moduleCode());

        // 公共课同课程族自动互认：OLDMATH(CALC) → MATH1 的槽位 S_MATH
        CourseRecognition math = r.recognitions().stream()
                .filter(x -> x.sourceCourseCode().equals("OLDMATH")).findFirst().orElseThrow();
        assertEquals(MappingBasis.PUBLIC_FAMILY_AUTO, math.basis());
        assertTrue(math.satisfiedSlotIds().contains("S_MATH"));
        assertEquals("MATH1", math.targetCourseCode());
        assertTrue(r.warnings().stream().anyMatch(w -> w.code().equals("PUBLIC_FAMILY_AUTO")));

        // 无依据专业课不擅自替代 → 待人工认定
        assertEquals(Set.of("WEIRD"),
                r.pendingRecognition().stream().map(UnrecognizedCourse::courseCode).collect(Collectors.toSet()));
        assertTrue(r.warnings().stream().anyMatch(w -> w.code().equals("UNRECOGNIZED_COURSE")));

        // 仍缺 S_B（B/B2 二选一）与 ELEC 6 学分 → 不毕业
        assertFalse(r.graduable());
        assertEquals(1, r.missingSlots().size());
        assertEquals("S_B", r.missingSlots().get(0).slotId());

        // 补修：S_B 选学分相同、代码字典序最小的 B；ELEC 缺口 6 的最少门数 = E1(2)+E3(4) 两门
        assertEquals(3, r.makeupPlan().totalCourseCount());
        ModuleMakeup reqMakeup = makeupFor(r, "REQ");
        assertEquals(1, reqMakeup.forcedItems().size());
        assertEquals("B", reqMakeup.forcedItems().get(0).courseCode());
        ModuleMakeup elecMakeup = makeupFor(r, "ELEC");
        assertEquals(List.of("E1", "E3"),
                elecMakeup.electivePicks().stream().map(MakeupItem::courseCode).toList());
        assertTrue(r.makeupPlan().feasible());
    }

    @Test
    void minorCreditsOffsetElectiveUpToCap() {
        List<GradeAttempt> attempts = new ArrayList<>();
        attempts.add(g("A", 80));
        attempts.add(g("B", 90));
        attempts.add(g("MATH1", 85));
        for (int i = 1; i <= 6; i++) {
            attempts.add(g("M" + i, 80)); // 辅修 12 学分
        }
        StudentCase c = new StudentCase(student("M1", "CS"), new StudentTranscript("M1", attempts));

        // 上限 10（与夹具 ELEC 模块对应）：12 辅修学分只抵 10，ELEC(要求6) 达标 → 毕业，但有封顶告警
        AuditPolicy cap10 = new AuditPolicy(
                RetakePolicy.BEST, SubstitutionCreditBasis.TARGET_PLAN_COURSE,
                new MinorPolicy("ELEC", Credits.of(10), true), true, 60);
        AuditResult r = service.audit(c, cap10);
        assertTrue(r.graduable());
        ModuleAudit elec = byModule(r, "ELEC");
        assertEquals(Credits.ZERO, elec.regularEarned());
        assertEquals(Credits.of(10), elec.minorApplied());
        assertEquals(Credits.of(10), elec.earnedCredits());
        assertTrue(r.warnings().stream().anyMatch(w -> w.code().equals("MINOR_OFFSET_CAP")));

        // 收紧上限到 2：只抵 2，缺口 4；最少 1 门 E3(4 学分) 即可补齐
        AuditPolicy tight = new AuditPolicy(
                RetakePolicy.BEST, SubstitutionCreditBasis.TARGET_PLAN_COURSE,
                new MinorPolicy("ELEC", Credits.of(2), true), true, 60);
        AuditResult r2 = service.audit(c, tight);
        assertFalse(r2.graduable());
        assertEquals(Credits.of(2), byModule(r2, "ELEC").minorApplied());
        assertEquals(Credits.of(4), byModule(r2, "ELEC").creditGap());
        assertEquals(1, r2.makeupPlan().totalCourseCount());
        assertEquals("E3", r2.makeupPlan().allItems().get(0).courseCode());
    }

    @Test
    void unapprovedSubstitutionRuleIsIgnoredButWarns() {
        StudentCase c = new StudentCase(
                student("U1", "CS"),
                new StudentTranscript("U1", List.of(g("WEIRD", 70))),
                List.of(), List.of(),
                List.of(new SubstitutionRule("RX", "WEIRD", null, "ELEC", null,
                        TestFixtures.PLAN_CS_2021, false, "未审批")));
        AuditResult r = audit(c);
        // 未审批规则不产生认定，WEIRD 进入待认定，ELEC 缺口 6
        assertTrue(r.recognitions().stream().noneMatch(x -> "WEIRD".equals(x.sourceCourseCode())));
        assertTrue(r.pendingRecognition().stream().anyMatch(u -> u.courseCode().equals("WEIRD")));
        assertTrue(r.warnings().stream().anyMatch(w -> w.code().equals("RULE_NOT_APPROVED")));
        assertEquals(Credits.of(6), byModule(r, "ELEC").creditGap());
    }

    @Test
    void policyMapAndResultAreStableAcrossRepeatedAudits() {
        StudentCase c = new StudentCase(student("H2", "CS"),
                new StudentTranscript("H2", List.of(g("A", 80), g("B", 80), g("MATH1", 80),
                        g("E1", 80), g("E2", 80))));
        AuditResult r1 = audit(c);
        AuditResult r2 = audit(c);
        assertEquals(r1.graduable(), r2.graduable());
        assertEquals(r1.makeupPlan().totalCourseCount(), r2.makeupPlan().totalCourseCount());
        // 服务无状态：同一 service 连续审核不同学生互不影响
        AuditResult other = audit(new StudentCase(student("H3", "CS"),
                new StudentTranscript("H3", List.of())));
        assertFalse(other.graduable());
        assertEquals(3, other.missingSlots().size());
    }
}