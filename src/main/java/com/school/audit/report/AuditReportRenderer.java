package com.school.audit.report;

import com.school.audit.model.AuditWarning;
import com.school.audit.model.PlanTrailEvent;
import com.school.audit.result.AuditResult;
import com.school.audit.result.AdoptedGrade;
import com.school.audit.result.CourseRecognition;
import com.school.audit.result.ModuleAudit;
import com.school.audit.result.ModuleMakeup;
import com.school.audit.result.SlotAudit;
import com.school.audit.result.UnrecognizedCourse;

import java.util.List;

/**
 * 把 {@link AuditResult} 渲染为教务科可读的纯文本审核报告（CLI / 日志 / 粘贴用）。
 * 后续若需要网页或 PDF，可直接基于同一结果模型另写渲染器。
 */
public final class AuditReportRenderer {

    private static final String LINE = "================================================================";
    private static final String THIN = "----------------------------------------------------------------";

    public String render(AuditResult r) {
        StringBuilder sb = new StringBuilder();
        sb.append(LINE).append('\n');
        sb.append("                  毕业资格审核报告\n");
        sb.append(LINE).append('\n');

        sb.append("学生：").append(r.student().name())
                .append("（学号 ").append(r.student().id()).append("）")
                .append("  入学年份：").append(r.student().enrollYear()).append('\n');
        sb.append("执行方案：").append(r.governingPlan().displayName()).append('\n');
        sb.append("成绩口径：重修=").append(r.policy().retakePolicy().label())
                .append("；替代学分=").append(r.policy().substitutionCreditBasis().label());
        if (r.policy().minorPolicy() != null && r.policy().minorPolicy().enabled()) {
            sb.append("；辅修抵扣上限 ").append(r.policy().minorPolicy().maxOffsetCredits())
                    .append(" 学分 → ").append(r.policy().minorPolicy().targetModuleCode());
        }
        sb.append('\n');

        sb.append(THIN).append('\n');
        sb.append("【方案选择轨迹】\n");
        for (PlanTrailEvent e : r.planTrail()) {
            sb.append("  ").append(e.seq()).append(". [").append(e.kind()).append("] ").append(e.detail()).append('\n');
        }

        sb.append(THIN).append('\n');
        sb.append("【总体结论】").append(r.graduable()
                ? "✔ 符合毕业条件，建议准予毕业"
                : "✘ 暂不符合毕业条件，差距见下").append('\n');
        sb.append("  总学分：要求 ").append(r.totalRequired())
                .append(" / 已认定 ").append(r.totalEarned())
                .append(" / 缺口 ").append(r.totalGap()).append('\n');

        sb.append(THIN).append('\n');
        sb.append("【模块审核明细】\n");
        for (ModuleAudit m : r.moduleAudits()) {
            String mark = m.satisfied() ? "✔" : "✘";
            sb.append(mark).append(' ').append(m.module().code()).append(" ")
                    .append(m.module().name())
                    .append("  学分要求 ").append(m.requiredCredits())
                    .append("，常规认定 ").append(m.regularEarned())
                    .append("，辅修抵扣 ").append(m.minorApplied())
                    .append("，合计 ").append(m.earnedCredits())
                    .append("，缺口 ").append(m.creditGap()).append('\n');
            for (SlotAudit s : m.slots()) {
                if (s.satisfied()) {
                    sb.append("    ✔ 槽位 ").append(s.slotId()).append("《").append(s.title()).append("》")
                            .append(" 由 ").append(s.satisfiedByCourseCode())
                            .append(" 认定（").append(evidenceBasis(s)).append("）\n");
                } else {
                    sb.append("    ✘ 槽位 ").append(s.slotId()).append("《").append(s.title()).append("》")
                            .append(" 未通过；备选课程：").append(String.join(" / ", s.alternatives())).append('\n');
                }
            }
        }

        sb.append(THIN).append('\n');
        sb.append("【重修/多次修读成绩采纳】\n");
        for (AdoptedGrade g : r.adoptedGrades()) {
            sb.append("  ").append(g.courseCode()).append("：采纳 ").append(g.adoptedScore())
                    .append(" 分（最高 ").append(g.highestScore()).append("，共 ")
                    .append(g.attemptCount()).append(" 次）→ ")
                    .append(g.passed() ? "合格" : "不合格").append("  ").append(g.detail()).append('\n');
        }

        sb.append(THIN).append('\n');
        sb.append("【课程替代与认定明细】\n");
        if (r.recognitions().isEmpty()) {
            sb.append("  （无）\n");
        }
        for (CourseRecognition rec : r.recognitions()) {
            sb.append("  · ").append(rec.sourceCourseCode()).append("《").append(rec.sourceCourseName())
                    .append("》").append(" 成绩 ").append(rec.adoptedScore())
                    .append(" → ").append(rec.basis().label())
                    .append("；计 ").append(rec.countedCredits()).append(" 学分")
                    .append(rec.moduleCode() != null ? "，模块 " + rec.moduleCode() : "，未归属模块")
                    .append(rec.satisfiedSlotIds().isEmpty() ? "" : "，满足槽位 " + rec.satisfiedSlotIds())
                    .append(rec.ruleId() != null ? "，规则 " + rec.ruleId() : "")
                    .append('\n');
            sb.append("      ").append(rec.note()).append('\n');
        }

        if (!r.pendingRecognition().isEmpty()) {
            sb.append(THIN).append('\n');
            sb.append("【待人工认定课程（口径不明，服务不擅自替代）】\n");
            for (UnrecognizedCourse u : r.pendingRecognition()) {
                sb.append("  ? ").append(u.courseCode()).append("《").append(u.courseName())
                        .append("》成绩 ").append(u.adoptedScore()).append("：").append(u.reason()).append('\n');
            }
        }

        if (!r.warnings().isEmpty()) {
            sb.append(THIN).append('\n');
            sb.append("【告警与口径留痕】\n");
            for (AuditWarning w : r.warnings()) {
                sb.append("  [").append(w.level()).append("] ").append(w.code()).append("：")
                        .append(w.message()).append('\n');
            }
        }

        sb.append(THIN).append('\n');
        sb.append("【补修建议（门数最少凑法）】\n");
        if (r.makeupPlan().isEmpty()) {
            sb.append("  无需补修。\n");
        } else {
            sb.append("  合计建议补修 ").append(r.makeupPlan().totalCourseCount())
                    .append(" 门；可行性：").append(r.makeupPlan().feasible() ? "可补齐" : "候选课程不足以补齐").append('\n');
            for (ModuleMakeup mm : r.makeupPlan().modules()) {
                sb.append("  ▶ 模块 ").append(mm.moduleCode()).append(" ").append(mm.moduleName())
                        .append("（原缺口 ").append(mm.currentGap()).
                        append("，建议后预计缺口 ").append(mm.projectedGap()).append("）\n");
                for (var item : mm.forcedItems()) {
                    sb.append("    [必修] ").append(item.courseCode()).append("《").append(item.courseName())
                            .append("》").append(item.credits()).append("学分 — ").append(item.reason()).append('\n');
                }
                for (var item : mm.electivePicks()) {
                    sb.append("    [凑分] ").append(item.courseCode()).append("《").append(item.courseName())
                            .append("》").append(item.credits()).append("学分 — ").append(item.reason()).append('\n');
                }
            }
        }

        sb.append(LINE).append('\n');
        sb.append("说明：本报告由毕业审核服务按既定口径自动生成；替代口径不明项已列入待认定，\n")
                .append("最终毕业资格以教务科复核与审批为准。\n");
        return sb.toString();
    }

    private String evidenceBasis(SlotAudit s) {
        if (s.ruleId() != null) {
            return "替代规则 " + s.ruleId() + " / " + s.mappingBasis();
        }
        return s.mappingBasis() == null ? "直接修读" : s.mappingBasis();
    }
}
