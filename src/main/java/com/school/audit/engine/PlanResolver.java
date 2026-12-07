package com.school.audit.engine;

import com.school.audit.catalog.PlanRepository;
import com.school.audit.model.AuditDataException;
import com.school.audit.model.AuditWarning;
import com.school.audit.model.PlanSwitchRecord;
import com.school.audit.model.PlanTrailEvent;
import com.school.audit.model.Student;
import com.school.audit.model.TransferRecord;
import com.school.audit.model.TrainingPlan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 确定学生本次审核执行哪一版培养方案。
 *
 * <p>选择优先级（学校常见学籍管理口径）：</p>
 * <ol>
 *   <li>入学时按 {@code (原专业, 入学年份)} 取方案版本，缺版本时就旧取最近；</li>
 *   <li>经审批的转专业记录按 order 依次应用：转入专业<b>同年级</b>方案成为现行方案，
 *       转专业的课程衔接由替代规则处理；</li>
 *   <li>经审批的换方案记录按 order 最后应用：显式指定的新版本成为现行方案。
 *       （先转专业、后换方案，符合"转专业定专业、方案切换定版本"的业务顺序。）</li>
 * </ol>
 */
public final class PlanResolver {

    private final PlanRepository plans;

    public PlanResolver(PlanRepository plans) {
        this.plans = plans;
    }

    public ResolvedPlan resolve(Student student,
                                List<TransferRecord> transfers,
                                List<PlanSwitchRecord> switches) {
        List<PlanTrailEvent> trail = new ArrayList<>();
        List<AuditWarning> warnings = new ArrayList<>();
        int seq = 1;

        // 1. 入学方案
        PlanRepository.PlanLookup initialLookup =
                plans.findApplicable(student.originalMajorCode(), student.enrollYear());
        if (!initialLookup.found()) {
            throw new AuditDataException("找不到学生 " + student.id() + " 原专业 "
                    + student.originalMajorCode() + " " + student.enrollYear()
                    + " 级的任何培养方案版本");
        }
        TrainingPlan current = initialLookup.plan();
        trail.add(PlanTrailEvent.initial(seq++, current.id(),
                "入学 " + student.enrollYear() + " 年，原专业 " + student.originalMajorCode()
                        + "，执行 " + current.displayName()));
        if (initialLookup.fallbackUsed()) {
            warnings.add(AuditWarning.warning("PLAN_VERSION_FALLBACK",
                    "专业 " + student.originalMajorCode() + " 无 " + student.enrollYear()
                            + " 级方案，按就旧原则采用最近版本 " + current.versionLabel()
                            + "（cohortYear=" + current.cohortYear() + "），请教务科确认"));
            trail.add(PlanTrailEvent.fallback(seq++, current.id(),
                    "无精确年份版本，回退到最近旧版本 " + current.id()));
        }

        // 2. 转专业（按 order）
        List<TransferRecord> approvedTransfers = transfers.stream()
                .filter(TransferRecord::approved)
                .sorted(Comparator.comparingInt(TransferRecord::order))
                .toList();
        for (TransferRecord t : approvedTransfers) {
            PlanRepository.PlanLookup targetLookup =
                    plans.findApplicable(t.toMajorCode(), student.enrollYear());
            if (!targetLookup.found()) {
                throw new AuditDataException("转专业记录 " + t.id() + " 转入专业 "
                        + t.toMajorCode() + " 找不到 " + student.enrollYear() + " 级培养方案");
            }
            TrainingPlan target = targetLookup.plan();
            trail.add(PlanTrailEvent.transfer(seq++, current.id(), target.id(),
                    "转专业 " + t.fromMajorCode() + " → " + t.toMajorCode()
                            + "（记录 " + t.id() + "，" + t.effectiveTerm() + "），"
                            + "执行转入专业同年级方案 " + target.displayName()));
            if (targetLookup.fallbackUsed()) {
                warnings.add(AuditWarning.warning("TRANSFER_PLAN_FALLBACK",
                        "转入专业 " + t.toMajorCode() + " 无 " + student.enrollYear()
                                + " 级方案，按就旧原则采用 " + target.versionLabel()
                                + "，请教务科确认"));
                trail.add(PlanTrailEvent.fallback(seq++, target.id(),
                        "转入专业无精确年份版本，回退 " + target.id()));
            }
            current = target;
        }
        if (transfers.stream().anyMatch(t -> !t.approved())) {
            warnings.add(AuditWarning.info("TRANSFER_NOT_APPROVED",
                    "存在未经审批的转专业记录，未据此改变执行方案"));
        }

        // 3. 换方案（按 order）
        List<PlanSwitchRecord> approvedSwitches = switches.stream()
                .filter(PlanSwitchRecord::approved)
                .sorted(Comparator.comparingInt(PlanSwitchRecord::order))
                .toList();
        for (PlanSwitchRecord s : approvedSwitches) {
            TrainingPlan target = plans.requireById(s.toPlanId());
            trail.add(PlanTrailEvent.planSwitch(seq++, current.id(), target.id(),
                    "换方案记录 " + s.id() + "（" + s.effectiveTerm() + "）："
                            + (s.reason() == null ? "经审批切换" : s.reason())
                            + "，执行 " + target.displayName()));
            current = target;
        }
        if (switches.stream().anyMatch(s -> !s.approved())) {
            warnings.add(AuditWarning.info("PLAN_SWITCH_NOT_APPROVED",
                    "存在未经审批的换方案记录，未据此切换方案"));
        }

        return new ResolvedPlan(current, List.copyOf(trail), List.copyOf(warnings));
    }
}
