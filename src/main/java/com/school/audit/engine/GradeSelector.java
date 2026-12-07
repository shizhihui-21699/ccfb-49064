package com.school.audit.engine;

import com.school.audit.model.AuditPolicy;
import com.school.audit.model.Course;
import com.school.audit.model.GradeAttempt;
import com.school.audit.model.RetakePolicy;
import com.school.audit.model.StudentTranscript;
import com.school.audit.result.AdoptedGrade;
import com.school.audit.catalog.CourseCatalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 重修/多次修读成绩采纳：按 {@link RetakePolicy} 把同一课程的多条记录
 * 收敛为一个用于毕业判定的成绩与合格结论。
 */
public final class GradeSelector {

    /**
     * @return 每门有修读记录的课程一条 {@link AdoptedGrade}，按课程代码排序
     */
    public List<AdoptedGrade> select(StudentTranscript transcript,
                                      CourseCatalog catalog,
                                      AuditPolicy policy) {
        Map<String, List<GradeAttempt>> byCourse = transcript.attemptsByCourse();
        List<AdoptedGrade> result = new ArrayList<>();

        for (String courseCode : byCourse.keySet().stream().sorted().toList()) {
            List<GradeAttempt> attempts = new ArrayList<>(byCourse.get(courseCode));
            attempts.sort(Comparator
                    .comparingInt(GradeAttempt::sequence)
                    .thenComparing(GradeAttempt::term, Comparator.nullsLast(Comparator.naturalOrder())));

            Course course = catalog.find(courseCode).orElse(null);
            int passLine = course != null ? course.passScore() : policy.defaultPassScore();

            int highest = attempts.stream().mapToInt(GradeAttempt::score).max().orElse(0);
            GradeAttempt last = attempts.get(attempts.size() - 1);
            int attemptCount = attempts.size();

            int adoptedScore;
            boolean passed;
            String detail;
            if (policy.retakePolicy() == RetakePolicy.LAST) {
                adoptedScore = last.score();
                passed = adoptedScore >= passLine;
                detail = attemptCount > 1
                        ? "共" + attemptCount + "次修读，按末次(" + last.term()
                          + " 第" + last.sequence() + "次)成绩 " + adoptedScore
                          + " 认定；最高成绩 " + highest
                        : "单次修读成绩 " + adoptedScore;
            } else {
                adoptedScore = highest;
                passed = highest >= passLine;
                if (attemptCount > 1) {
                    GradeAttempt bestAttempt = attempts.stream()
                            .max(Comparator.comparingInt(GradeAttempt::score)).orElse(last);
                    detail = "共" + attemptCount + "次修读（含重修/补考），学分只计一次；"
                            + "按就高口径采纳最高成绩 " + highest + "（" + bestAttempt.term()
                            + " 第" + bestAttempt.sequence() + "次），及格线 " + passLine
                            + "，" + (passed ? "认定通过" : "仍无合格记录");
                } else {
                    detail = "单次修读成绩 " + adoptedScore + "，及格线 " + passLine
                            + "，" + (passed ? "通过" : "不通过");
                }
            }

            result.add(new AdoptedGrade(courseCode, adoptedScore, highest, attemptCount,
                    passed, policy.retakePolicy(), detail));
        }
        return result;
    }
}
