package com.school.audit.demo;

import com.school.audit.model.AuditPolicy;
import com.school.audit.result.AuditResult;
import com.school.audit.report.AuditReportRenderer;

/**
 * 命令行演示入口：运行内置的五个典型学生案例并打印审核报告。
 *
 * <pre>
 *   mvn -q compile exec:java
 * </pre>
 */
public final class AuditCli {

    public static void main(String[] args) {
        DemoSchool school = DemoSchool.build();
        AuditReportRenderer renderer = new AuditReportRenderer();
        AuditPolicy policy = AuditPolicy.defaults();

        System.out.println("毕业审核服务演示 —— 内置 5 个典型案例（口径："
                + policy.retakePolicy().label() + " / 辅修上限 "
                + policy.minorPolicy().maxOffsetCredits() + " 学分）\n");

        int passed = 0;
        for (int i = 0; i < school.cases.size(); i++) {
            var studentCase = school.cases.get(i);
            AuditResult result = school.auditService.audit(studentCase, policy);
            System.out.println(renderer.render(result));
            if (result.graduable()) {
                passed++;
            }
        }

        System.out.println("================================================================\n"
                + "案例汇总：" + passed + " / " + school.cases.size()
                + " 名学生在当前口径下符合毕业条件。\n"
                + "运行测试：mvn test    （含重修口径、版本选择、替代认定、辅修封顶、\n"
                + "最少门数求解器与暴力对拍等用例）");
    }
}
