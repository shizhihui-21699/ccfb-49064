package com.school.audit.engine;

import com.school.audit.model.AuditPolicy;
import com.school.audit.model.AttemptKind;
import com.school.audit.model.GradeAttempt;
import com.school.audit.model.RetakePolicy;
import com.school.audit.model.StudentTranscript;
import com.school.audit.result.AdoptedGrade;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradeSelectorTest {

    private final GradeSelector selector = new GradeSelector();
    private final com.school.audit.catalog.CourseCatalog catalog = TestFixtures.catalog();

    private StudentTranscript transcript(String code, GradeAttempt... attempts) {
        return new StudentTranscript("S1", List.of(attempts));
    }

    private Map<String, AdoptedGrade> select(StudentTranscript t, RetakePolicy policy) {
        AuditPolicy p = AuditPolicy.defaults().withRetakePolicy(policy);
        return selector.select(t, catalog, p).stream()
                .collect(java.util.stream.Collectors.toMap(AdoptedGrade::courseCode, g -> g));
    }

    @Test
    void bestPolicyAdoptsHighestAndCountsPassIfAnyAttemptPassed() {
        StudentTranscript t = transcript("A",
                new GradeAttempt("A", "2021-1", 1, 45, AttemptKind.NORMAL),
                new GradeAttempt("A", "2022-1", 2, 78, AttemptKind.RETAKE));

        AdoptedGrade g = select(t, RetakePolicy.BEST).get("A");
        assertEquals(78, g.adoptedScore());
        assertEquals(78, g.highestScore());
        assertEquals(2, g.attemptCount());
        assertTrue(g.passed(), "就高口径下重修通过即认定通过");
    }

    @Test
    void lastPolicyUsesFinalAttemptEvenIfEarlierWasBetter() {
        // 第一次 72 已通过，重修刷分反而考 55：末次口径下该课程不通过
        StudentTranscript t = transcript("A",
                new GradeAttempt("A", "2021-1", 1, 72, AttemptKind.NORMAL),
                new GradeAttempt("A", "2022-1", 2, 55, AttemptKind.RETAKE));

        AdoptedGrade best = select(t, RetakePolicy.BEST).get("A");
        assertTrue(best.passed());
        assertEquals(72, best.adoptedScore());

        AdoptedGrade last = select(t, RetakePolicy.LAST).get("A");
        assertFalse(last.passed(), "末次口径以最后一次成绩为准");
        assertEquals(55, last.adoptedScore());
    }

    @Test
    void allAttemptsBelowPassLineRemainsFailedUnderBest() {
        StudentTranscript t = transcript("A",
                new GradeAttempt("A", "2021-1", 1, 50),
                new GradeAttempt("A", "2022-1", 2, 58, AttemptKind.RETAKE));
        AdoptedGrade g = select(t, RetakePolicy.BEST).get("A");
        assertFalse(g.passed());
        assertEquals(58, g.adoptedScore());
    }

    @Test
    void unknownCourseFallsBackToDefaultPassScore() {
        StudentTranscript t = transcript("ZZZ", new GradeAttempt("ZZZ", "2021-1", 1, 59));
        AdoptedGrade g = selector.select(t, catalog, AuditPolicy.defaults()).stream()
                .filter(x -> x.courseCode().equals("ZZZ")).findFirst().orElseThrow();
        assertFalse(g.passed(), "目录外课程按默认及格线 60 判定");
    }
}
