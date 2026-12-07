# graduation-audit-service（毕业资格审核服务）

教务科每年六月按培养方案给毕业生做资格审核的 Java 服务。输入学生修课成绩、
入学年份、转专业与换方案记录，输出：**能否毕业、每个模块/课程槽的满足情况、
成绩与替代认定依据、待人工认定课程、以及学分缺口下"补修门数最少"的凑法**。

纯 Java 17 实现，零运行时外部依赖（仅测试用 JUnit 5），可直接作为领域服务
嵌入 Spring Boot / 教务系统，或用 CLI 运行内置案例。

## 它解决了题目里的每个棘手点

| 需求 | 实现 | 关键类 / 测试 |
|---|---|---|
| 培养方案按入学年份分版本 | `TrainingPlan(major, cohortYear)` + `PlanRepository.findApplicable`，精确匹配、缺版本就旧回退并告警 | `PlanResolver`、`PlanResolverTest` |
| 转专业在新旧方案间做课程替代 | 转专业→执行转入专业同年级方案；`SubstitutionRule` 支持"课顶课"和"学分入模块"；另有公共课课程族自动互认兜底 | `PlanResolver`、`RecognitionEngine`、`AuditServiceTest#transfer...` |
| 换方案记录 | `PlanSwitchRecord` 按 order 最后生效，轨迹全程留痕 | `PlanResolverTest#approvedPlanSwitch...`、`DemoSchoolAuditTest#sunPlanSwitch...` |
| 重修算哪一次成绩 | `RetakePolicy.BEST`（默认就高、学分只计一次）/ `LAST`（末次覆盖）可配，口径翻转结论有测试 | `GradeSelector`、`GradeSelectorTest`、`AuditServiceTest#retakePolicy...` |
| 辅修学分顶选修但有上限 | `MinorPolicy(targetModule, maxCredits=10)`，聚合时封顶并提示溢出 | `AuditService`、`AuditServiceTest#minor...`、`DemoSchoolAuditTest#zhaoMinor...` |
| 学分不够找补修门数最少的凑法 | 记忆化精确 DP（最小门数覆盖），同分按超额/字典序决胜；300 组随机与暴力对拍 | `MinCreditCoverSolver`、`MakeupPlanner`、`MinCreditCoverSolverTest` |
| 替代口径不明时拍板 | 默认口径全部集中在 `AuditPolicy`，详见 [`docs/POLICY.md`](docs/POLICY.md)；无依据专业课进"待人工认定"，不擅自替代 | `RecognitionEngine`、报告告警 |

内置 5 个虚构但口径真实的案例（`DemoSchool`）：

1. **张启航**：2021 级计算机，按 2021 版方案全通过 → ✔ 准予毕业；
2. **李重修**：数据结构首考 52、重修 78（就高通过），专业选修缺 12 学分 →
   推荐 `CSE502/CSE504/CSE506/CSE510` 四门各 3 学分（4 门是理论最少：3 门最多 11 学分）；
3. **王转专业**：软件工程→计算机，8 条替代规则认定 8 项要求，1 门无审批专题课
   待人工认定，共列出 **17 门**补修（含 10 个缺失必修槽 + 通识/选修最优凑法）；
4. **赵辅修**：14 辅修学分按 10 上限抵专业选修，仍差 2 学分 → 推荐 1 门 `CSE509`；
5. **孙换版**：2020 级计算机经审批切换到 2021 版方案，按 3 条换方案规则认定。

## 快速开始

环境：JDK 17+（本仓库在 JDK 27 上以 `--release 17` 编译验证）、Maven 3.9+。

```bash
# 运行全部 27 个测试（含求解器暴力对拍）
mvn test

# 编译并运行 CLI 演示（打印 5 份中文审核报告）
mvn -q compile
java -Dfile.encoding=UTF-8 -cp target/classes com.school.audit.demo.AuditCli
# 或：
scripts/run-demo.sh

# 或打包后直接运行可执行 jar（主类已写入 Manifest）
mvn -q package -DskipTests
java -Dfile.encoding=UTF-8 -jar target/graduation-audit-1.0.0.jar
```

> 若 `mvn exec:java` 的 exec 插件依赖未缓存，直接用上面的 `java -cp` 即可；
> 本服务主代码不依赖任何第三方库。

## 作为服务调用

```java
// 1. 主数据：课程目录 + 各年份版本培养方案（通常来自教务库/配置）
CourseCatalog catalog = new CourseCatalog(List.of(
        new Course("CS201", "数据结构", 4.0, CourseCategory.MAJOR_REQUIRED),
        // ...
));
PlanRepository plans = new PlanRepository(List.of(csPlan2021, sePlan2021, csPlan2020));

// 2. 组装一次审核输入
Student student = new Student("S2021003", "王转专业", 2021, "SE");
StudentTranscript transcript = new StudentTranscript(student.id(), List.of(
        new GradeAttempt("SE101", "2021-2022-1", 1, 88),
        new GradeAttempt("CS201", "2022-2023-1", 2, 78, AttemptKind.RETAKE)
        // ...
));
StudentCase studentCase = new StudentCase(
        student, transcript,
        List.of(new TransferRecord("T001", student.id(), "SE", "CS",
                "2022-2023-1", 1, true, "转专业")),
        List.of(),                       // 换方案记录
        List.of(new SubstitutionRule("R01", "SE101", "CS101", null, null,
                "PLAN_CS_2021", true, "课程对照")));

// 3. 审核（默认口径；也可传入自定义 AuditPolicy）
AuditService service = new AuditService(catalog, plans);
AuditResult result = service.audit(studentCase);

if (result.graduable()) {
    // 准予毕业
} else {
    result.missingSlots();      // 未满足的课程槽（必修/限选）
    result.moduleAudits();      // 各模块学分缺口与认定证据
    result.pendingRecognition();// 待教务科人工认定的课程
    result.makeupPlan();        // 最少门数补修方案（每模块 forced + 最优凑分）
}

// 换一套口径重审（例如学校规定重修以末次成绩为准）
AuditResult lastPolicy = service.audit(studentCase,
        AuditPolicy.defaults().withRetakePolicy(RetakePolicy.LAST));

// 渲染成文本报告（也可自行把 AuditResult 映射成 JSON / 页面 / PDF）
System.out.println(new AuditReportRenderer().render(result));
```

`AuditService` 构造后无状态、线程安全，可直接声明为 Spring `@Service`，
在 Controller 中把请求 DTO 映射为 `StudentCase` 后调用。

## 工程结构

```
src/main/java/com/school/audit/
├── model/        # 领域模型：Credits、Course、TrainingPlan/PlanModule/CourseSlot/ElectivePool、
│                 #   GradeAttempt/StudentTranscript、Student、TransferRecord、PlanSwitchRecord、
│                 #   SubstitutionRule、AuditPolicy/RetakePolicy/MinorPolicy 等
├── catalog/      # CourseCatalog、PlanRepository（版本查找）
├── engine/       # PlanResolver（方案选择）、GradeSelector（重修口径）、PlanIndex、
│                 #   RecognitionEngine（认定优先级链）、MinCreditCoverSolver（最少门数 DP）、
│                 #   MakeupPlanner、AuditService（门面编排）
├── result/       # AuditResult / ModuleAudit / SlotAudit / CourseRecognition / MakeupPlan 等
├── report/       # AuditReportRenderer（中文文本报告）
└── demo/         # DemoSchool（5 个典型案例主数据）、AuditCli
src/test/java/... # 27 个 JUnit 5 用例：口径、版本、替代、辅修、求解器对拍、端到端场景
docs/POLICY.md    # 全部"拍板"口径与理由
scripts/run-demo.sh
```

## 审核流水线

```
StudentCase ──► PlanResolver      现行方案（入学年份版本 → 转专业同年级 → 换方案）
           ──► GradeSelector      每条课程的多次成绩 → 采纳成绩/合格结论
           ──► RecognitionEngine  规则→直配→学分池→辅修→公共课族→待认定
           ──► 模块聚合           槽位满足 + 学分累加 + 辅修封顶
           ──► 毕业判定           模块全达标 && 总学分无缺口
           ──► MakeupPlanner      缺失槽必修项 + 最少门数学分凑法（精确 DP）
           ──► AuditResult        + 中文报告
```

## 测试

```
Tests run: 27, Failures: 0, Errors: 0, Skipped: 0
```

覆盖：成绩就高/末次口径与结论翻转；版本精确/回退/转专业/换方案/链式顺序；
替代规则（课顶课、学分入模块、未审批不生效、作用域）；公共课族自动互认；
待人工认定；辅修 10 学分封顶与自定义上限；求解器已知最优、零缺口、不可行、
空候选、以及 300 组随机实例与暴力枚举对拍；`DemoSchool` 五个场景的全部关键数字。

## 后续可扩展

- 接入教务库/JSON：把 `Course`、`TrainingPlan`、`StudentCase` 做持久化与反序列化
  （模型均为不可变 record，加 Jackson 即可）；
- 暴露 REST：`POST /api/audit` 返回 `AuditResult`（可加 Jackson 序列化）；
- 学位审核：在毕业结果之上叠加绩点、外语、答辩等学位规则；
- 更大规模凑法：当前 DP 状态为 O(n·缺口单位)，单模块百门候选/百分缺口仍轻松；
  若引入跨模块共享课程，可把求解器升级为带模块约束的多背包/集合覆盖。
