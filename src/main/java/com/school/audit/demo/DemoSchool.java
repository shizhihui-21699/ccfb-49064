package com.school.audit.demo;

import com.school.audit.catalog.CourseCatalog;
import com.school.audit.catalog.PlanRepository;
import com.school.audit.engine.AuditService;
import com.school.audit.model.AttemptKind;
import com.school.audit.model.Course;
import com.school.audit.model.CourseCategory;
import com.school.audit.model.CourseSlot;
import com.school.audit.model.GradeAttempt;
import com.school.audit.model.PlanModule;
import com.school.audit.model.PlanSwitchRecord;
import com.school.audit.model.Student;
import com.school.audit.model.StudentCase;
import com.school.audit.model.StudentTranscript;
import com.school.audit.model.SubstitutionRule;
import com.school.audit.model.TrainingPlan;
import com.school.audit.model.TransferRecord;
import com.school.audit.model.ElectivePool;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 演示用学校主数据与五个典型学生案例。数据为虚构但口径贴合常见高校：
 * <ul>
 *   <li>张启航：2021 级计算机，全部按 2021 版方案通过 → 正常毕业；</li>
 *   <li>李重修：数据结构先挂后重修（就高口径通过），专业选修学分缺口 12，
 *       求解器给出 4 门 3 学分的最少门数凑法；</li>
 *   <li>王转专业：2021 级软件工程转入计算机，8 条替代规则衔接新旧方案，
 *       1 门课程无依据列入待人工认定，报告给出 17 门补修计划；</li>
 *   <li>赵辅修：14 学分辅修按 10 学分上限抵专业选修，仍差 2 学分，推荐 1 门课；</li>
 *   <li>孙换版：2020 级计算机经审批切换到 2021 版方案，按换方案规则认定。</li>
 * </ul>
 */
public final class DemoSchool {

    public final CourseCatalog catalog;
    public final PlanRepository planRepository;
    public final AuditService auditService;
    public final List<StudentCase> cases;

    private DemoSchool(CourseCatalog catalog, PlanRepository planRepository, List<StudentCase> cases) {
        this.catalog = catalog;
        this.planRepository = planRepository;
        this.auditService = new AuditService(catalog, planRepository);
        this.cases = List.copyOf(cases);
    }

    public static DemoSchool build() {
        List<Course> courses = allCourses();
        CourseCatalog catalog = new CourseCatalog(courses);
        List<TrainingPlan> plans = List.of(csPlan2021(), sePlan2021(), csPlan2020());
        PlanRepository planRepository = new PlanRepository(plans);
        List<StudentCase> cases = List.of(
                zhangPerfect(),
                liRetake(),
                wangTransfer(),
                zhaoMinor(),
                sunPlanSwitch());
        return new DemoSchool(catalog, planRepository, cases);
    }

    // ------------------------------------------------------------------
    // 课程目录
    // ------------------------------------------------------------------

    private static List<Course> allCourses() {
        List<Course> c = new ArrayList<>();
        // 公共基础课（全校统一代码，带课程族）
        c.add(new Course("MATH101", "高等数学A(上)", 5.0, CourseCategory.PUBLIC_BASIC, "CALC_A"));
        c.add(new Course("MATH102", "高等数学A(下)", 5.0, CourseCategory.PUBLIC_BASIC, "CALC_B"));
        c.add(new Course("MATH201", "线性代数", 3.0, CourseCategory.PUBLIC_BASIC, "LINEAR"));
        c.add(new Course("MATH202", "概率论与数理统计", 3.0, CourseCategory.PUBLIC_BASIC, "PROB"));
        c.add(new Course("ENG101", "大学英语(1)", 3.0, CourseCategory.PUBLIC_BASIC, "ENGLISH"));
        c.add(new Course("ENG102", "大学英语(2)", 3.0, CourseCategory.PUBLIC_BASIC, "ENGLISH"));
        c.add(new Course("POL101", "思想道德与法治", 3.0, CourseCategory.PUBLIC_BASIC, "POLITICS"));
        c.add(new Course("POL102", "马克思主义基本原理", 3.0, CourseCategory.PUBLIC_BASIC, "POLITICS"));
        c.add(new Course("PHE101", "体育(1)", 1.0, CourseCategory.PUBLIC_BASIC, "PE"));
        c.add(new Course("PHE102", "体育(2)", 1.0, CourseCategory.PUBLIC_BASIC, "PE"));
        // 通识选修课
        for (String[] g : new String[][]{
                {"GEN101", "中国传统文化"}, {"GEN102", "心理学与生活"},
                {"GEN103", "艺术鉴赏"}, {"GEN104", "创新创业基础"},
                {"GEN105", "环境与可持续发展"}, {"GEN106", "国际关系"},
                {"GEN107", "科技史概论"}, {"GEN108", "书法基础"}}) {
            c.add(new Course(g[0], g[1], 2.0, CourseCategory.GENERAL_ELECTIVE));
        }
        // 计算机学科基础与核心
        c.add(new Course("CS101", "程序设计基础", 4.0, CourseCategory.MAJOR_BASIC, "PROG_INTRO"));
        c.add(new Course("CS102", "离散数学", 3.0, CourseCategory.MAJOR_BASIC, "DISCRETE"));
        c.add(new Course("CS104", "数字逻辑", 3.0, CourseCategory.MAJOR_BASIC, "DIGITAL_LOGIC"));
        c.add(new Course("CS106", "面向对象程序设计", 3.0, CourseCategory.MAJOR_BASIC, "OOP"));
        c.add(new Course("CS201", "数据结构", 4.0, CourseCategory.MAJOR_REQUIRED, "DATA_STRUCT"));
        c.add(new Course("CS202", "计算机组成原理", 4.0, CourseCategory.MAJOR_REQUIRED, "CO"));
        c.add(new Course("CS203", "操作系统", 4.0, CourseCategory.MAJOR_REQUIRED, "OS"));
        c.add(new Course("CS204", "计算机网络", 3.0, CourseCategory.MAJOR_REQUIRED, "NETWORK"));
        c.add(new Course("CS301", "数据库系统", 3.0, CourseCategory.MAJOR_REQUIRED, "DB"));
        c.add(new Course("CS302", "软件工程", 3.0, CourseCategory.MAJOR_REQUIRED, "SE"));
        c.add(new Course("CS303", "算法设计与分析", 3.0, CourseCategory.MAJOR_REQUIRED, "ALGO"));
        c.add(new Course("CS304", "计算机体系结构", 4.0, CourseCategory.MAJOR_REQUIRED, "ARCH"));
        c.add(new Course("CS307", "人机交互", 2.0, CourseCategory.MAJOR_REQUIRED, "HCI"));
        c.add(new Course("CS308", "专业英语", 2.0, CourseCategory.MAJOR_REQUIRED, "PRO_ENGLISH"));
        c.add(new Course("CS401", "编译原理", 3.0, CourseCategory.MAJOR_REQUIRED, "COMPILER"));
        // 专业选修池
        String[][] electives = {
                {"CSE501", "人工智能导论", "2"}, {"CSE502", "机器学习", "3"},
                {"CSE503", "Web开发技术", "2"}, {"CSE504", "信息安全", "3"},
                {"CSE505", "云计算导论", "2"}, {"CSE506", "大数据技术", "3"},
                {"CSE507", "嵌入式系统", "4"}, {"CSE508", "游戏设计基础", "2"},
                {"CSE509", "移动应用开发", "2"}, {"CSE510", "数据可视化", "3"},
                {"CSE511", "区块链导论", "2"}, {"CSE512", "网络攻防实践", "2"},
                {"CSE513", "自然语言处理", "3"}, {"CSE514", "计算机图形学", "4"}};
        for (String[] e : electives) {
            c.add(new Course(e[0], e[1], Double.parseDouble(e[2]), CourseCategory.MAJOR_ELECTIVE));
        }
        // 实践与毕业设计
        c.add(new Course("CSP901", "专业实习", 4.0, CourseCategory.PRACTICE));
        c.add(new Course("CST901", "毕业设计", 12.0, CourseCategory.THESIS));
        // 辅修课程
        String[][] minors = {
                {"MIN001", "管理学原理"}, {"MIN002", "经济学基础"}, {"MIN003", "会计学基础"},
                {"MIN004", "市场营销"}, {"MIN005", "财务管理"}, {"MIN006", "经济法"},
                {"MIN007", "组织行为学"}, {"MIN008", "商务谈判"}};
        for (String[] m : minors) {
            c.add(new Course(m[0], m[1], 2.0, CourseCategory.MINOR));
        }
        // 软件工程旧专业课程（2021 级 SE 方案，转专业前修读）
        c.add(new Course("SE101", "程序设计导论", 4.0, CourseCategory.MAJOR_BASIC, "PROG_INTRO"));
        c.add(new Course("SE201", "数据结构(软件工程)", 4.0, CourseCategory.MAJOR_REQUIRED, "DATA_STRUCT"));
        c.add(new Course("SE103", "计算机硬件基础", 4.0, CourseCategory.MAJOR_BASIC, "CO"));
        c.add(new Course("SE301", "软件工程导论", 3.0, CourseCategory.MAJOR_REQUIRED, "SE"));
        c.add(new Course("SE302", "数据库原理", 3.0, CourseCategory.MAJOR_REQUIRED, "DB"));
        c.add(new Course("SE303", "操作系统原理", 4.0, CourseCategory.MAJOR_REQUIRED, "OS"));
        c.add(new Course("SE304", "计算机网络原理", 3.0, CourseCategory.MAJOR_REQUIRED, "NETWORK"));
        c.add(new Course("SE401", "工程实践与实习", 4.0, CourseCategory.PRACTICE));
        c.add(new Course("SE399", "软件新技术专题", 2.0, CourseCategory.MAJOR_ELECTIVE));
        // 计算机 2020 旧版方案课程（换方案学生原方案）
        c.add(new Course("CS100", "计算机导论(2020版)", 2.0, CourseCategory.MAJOR_BASIC, "CS_INTRO"));
        c.add(new Course("CS200", "数据结构(2020版)", 4.0, CourseCategory.MAJOR_REQUIRED, "DATA_STRUCT"));
        c.add(new Course("CS300", "操作系统(2020版)", 4.0, CourseCategory.MAJOR_REQUIRED, "OS"));
        return c;
    }

    // ------------------------------------------------------------------
    // 培养方案
    // ------------------------------------------------------------------

    private static TrainingPlan csPlan2021() {
        List<CourseSlot> pubSlots = List.of(
                new CourseSlot("PUB_MATH101", "PUB", "高等数学A(上)", "MATH101"),
                new CourseSlot("PUB_MATH102", "PUB", "高等数学A(下)", "MATH102"),
                new CourseSlot("PUB_MATH201", "PUB", "线性代数", "MATH201"),
                new CourseSlot("PUB_MATH202", "PUB", "概率论与数理统计", "MATH202"),
                new CourseSlot("PUB_ENG101", "PUB", "大学英语(1)", "ENG101"),
                new CourseSlot("PUB_ENG102", "PUB", "大学英语(2)", "ENG102"),
                new CourseSlot("PUB_POL101", "PUB", "思想道德与法治", "POL101"),
                new CourseSlot("PUB_POL102", "PUB", "马克思主义基本原理", "POL102"),
                new CourseSlot("PUB_PHE101", "PUB", "体育(1)", "PHE101"),
                new CourseSlot("PUB_PHE102", "PUB", "体育(2)", "PHE102"));
        ElectivePool genPool = new ElectivePool("POOL_GEN", "PUB", "通识选修课池",
                Set.of("GEN101", "GEN102", "GEN103", "GEN104",
                        "GEN105", "GEN106", "GEN107", "GEN108"));
        PlanModule pub = new PlanModule("PUB", "公共基础平台", PlanModule.ModuleKind.PUBLIC,
                com.school.audit.model.Credits.of(46), pubSlots, List.of(genPool));

        List<CourseSlot> basicSlots = List.of(
                new CourseSlot("BASIC_CS101", "BASIC", "程序设计基础", "CS101"),
                new CourseSlot("BASIC_CS102", "BASIC", "离散数学", "CS102"),
                new CourseSlot("BASIC_CS104", "BASIC", "数字逻辑", "CS104"),
                new CourseSlot("BASIC_CS106", "BASIC", "面向对象程序设计", "CS106"),
                new CourseSlot("BASIC_CS201", "BASIC", "数据结构", "CS201"),
                new CourseSlot("BASIC_CS202", "BASIC", "计算机组成原理", "CS202"));
        PlanModule basic = new PlanModule("BASIC", "学科基础平台", PlanModule.ModuleKind.MAJOR_BASIC,
                com.school.audit.model.Credits.of(21), basicSlots, List.of());

        List<CourseSlot> reqSlots = List.of(
                new CourseSlot("REQ_CS203", "REQ", "操作系统", "CS203"),
                new CourseSlot("REQ_CS204", "REQ", "计算机网络", "CS204"),
                new CourseSlot("REQ_CS301", "REQ", "数据库系统", "CS301"),
                new CourseSlot("REQ_CS302", "REQ", "软件工程", "CS302"),
                new CourseSlot("REQ_CS303", "REQ", "算法设计与分析", "CS303"),
                new CourseSlot("REQ_CS304", "REQ", "计算机体系结构", "CS304"),
                new CourseSlot("REQ_CS307", "REQ", "人机交互", "CS307"),
                new CourseSlot("REQ_CS308", "REQ", "专业英语", "CS308"),
                new CourseSlot("REQ_CS401", "REQ", "编译原理", "CS401"));
        PlanModule req = new PlanModule("REQ", "专业核心必修模块", PlanModule.ModuleKind.MAJOR_REQUIRED,
                com.school.audit.model.Credits.of(27), reqSlots, List.of());

        ElectivePool csePool = new ElectivePool("POOL_CSE", "MAJ_ELEC", "专业选修课池",
                Set.of("CSE501", "CSE502", "CSE503", "CSE504", "CSE505", "CSE506", "CSE507", "CSE508",
                        "CSE509", "CSE510", "CSE511", "CSE512", "CSE513", "CSE514"));
        PlanModule majorElec = new PlanModule("MAJ_ELEC", "专业选修模块", PlanModule.ModuleKind.ELECTIVE,
                com.school.audit.model.Credits.of(20), List.of(), List.of(csePool));

        PlanModule practice = new PlanModule("PRACTICE", "实践环节", PlanModule.ModuleKind.PRACTICE,
                com.school.audit.model.Credits.of(4),
                List.of(new CourseSlot("PRAC_CSP901", "PRACTICE", "专业实习", "CSP901")), List.of());
        PlanModule thesis = new PlanModule("THESIS", "毕业设计", PlanModule.ModuleKind.THESIS,
                com.school.audit.model.Credits.of(12),
                List.of(new CourseSlot("THESIS_CST901", "THESIS", "毕业设计", "CST901")), List.of());

        return new TrainingPlan("PLAN_CS_2021", "CS", "计算机科学与技术", "2021版", 2021,
                com.school.audit.model.Credits.of(130),
                List.of(pub, basic, req, majorElec, practice, thesis));
    }

    private static TrainingPlan sePlan2021() {
        List<CourseSlot> slots = List.of(
                new CourseSlot("SE_SLOT_101", "SE_BASE", "程序设计导论", "SE101"),
                new CourseSlot("SE_SLOT_201", "SE_BASE", "数据结构(软件工程)", "SE201"),
                new CourseSlot("SE_SLOT_103", "SE_BASE", "计算机硬件基础", "SE103"),
                new CourseSlot("SE_SLOT_301", "SE_BASE", "软件工程导论", "SE301"),
                new CourseSlot("SE_SLOT_302", "SE_BASE", "数据库原理", "SE302"),
                new CourseSlot("SE_SLOT_303", "SE_BASE", "操作系统原理", "SE303"),
                new CourseSlot("SE_SLOT_304", "SE_BASE", "计算机网络原理", "SE304"),
                new CourseSlot("SE_SLOT_401", "SE_BASE", "工程实践与实习", "SE401"));
        PlanModule base = new PlanModule("SE_BASE", "软件工程基础平台", PlanModule.ModuleKind.MAJOR_BASIC,
                com.school.audit.model.Credits.of(29), slots, List.of());
        return new TrainingPlan("PLAN_SE_2021", "SE", "软件工程", "2021版", 2021,
                com.school.audit.model.Credits.of(29), List.of(base));
    }

    private static TrainingPlan csPlan2020() {
        List<CourseSlot> slots = List.of(
                new CourseSlot("OLD_CS100", "OLD_BASE", "计算机导论(2020版)", "CS100"),
                new CourseSlot("OLD_CS200", "OLD_BASE", "数据结构(2020版)", "CS200"),
                new CourseSlot("OLD_CS300", "OLD_BASE", "操作系统(2020版)", "CS300"));
        PlanModule base = new PlanModule("OLD_BASE", "2020版专业基础", PlanModule.ModuleKind.MAJOR_BASIC,
                com.school.audit.model.Credits.of(10), slots, List.of());
        return new TrainingPlan("PLAN_CS_2020", "CS", "计算机科学与技术", "2020版", 2020,
                com.school.audit.model.Credits.of(10), List.of(base));
    }

    // ------------------------------------------------------------------
    // 学生案例
    // ------------------------------------------------------------------

    private static StudentCase zhangPerfect() {
        Student student = new Student("S2021001", "张启航", 2021, "CS");
        List<GradeAttempt> attempts = new ArrayList<>();
        for (CourseSlot slot : csPlan2021().allSlots()) {
            attempts.add(a(slot.alternativeCourseCodes().get(0), "2022-2023-1", 1, 82 + (slot.id().hashCode() & 7)));
        }
        for (String code : List.of("GEN101", "GEN102", "GEN103", "GEN104", "GEN105", "GEN106", "GEN107", "GEN108")) {
            attempts.add(a(code, "2022-2023-2", 1, 80 + (code.hashCode() & 9)));
        }
        for (String code : List.of("CSE501", "CSE502", "CSE503", "CSE504", "CSE505", "CSE506", "CSE507", "CSE508")) {
            attempts.add(a(code, "2023-2024-1", 1, 78 + (code.hashCode() & 12)));
        }
        return new StudentCase(student, new StudentTranscript(student.id(), attempts));
    }

    private static StudentCase liRetake() {
        Student student = new Student("S2021002", "李重修", 2021, "CS");
        List<GradeAttempt> attempts = new ArrayList<>();
        // 全部方案槽先按通过生成，随后把 CS201 替换为"首挂 + 重修通过"两条记录
        for (CourseSlot slot : csPlan2021().allSlots()) {
            String code = slot.alternativeCourseCodes().get(0);
            if ("CS201".equals(code)) {
                continue;
            }
            attempts.add(a(code, "2022-2023-1", 1, 75 + (slot.id().hashCode() & 10)));
        }
        attempts.add(new GradeAttempt("CS201", "2022-2023-2", 1, 52, AttemptKind.NORMAL));
        attempts.add(new GradeAttempt("CS201", "2023-2024-1", 2, 78, AttemptKind.RETAKE));
        for (String code : List.of("GEN101", "GEN102", "GEN103", "GEN104", "GEN105", "GEN106", "GEN107", "GEN108")) {
            attempts.add(a(code, "2022-2023-2", 1, 82));
        }
        // 专业选修只修了 4 门 2 学分课，共 8 学分 → 缺口 12
        attempts.add(a("CSE501", "2023-2024-1", 1, 82));
        attempts.add(a("CSE503", "2023-2024-1", 1, 76));
        attempts.add(a("CSE505", "2023-2024-2", 1, 88));
        attempts.add(a("CSE508", "2023-2024-2", 1, 79));
        return new StudentCase(student, new StudentTranscript(student.id(), attempts));
    }

    private static StudentCase wangTransfer() {
        Student student = new Student("S2021003", "王转专业", 2021, "SE");
        List<GradeAttempt> attempts = new ArrayList<>();
        // 全校统一公共课（同代码直接对应）
        attempts.add(a("MATH101", "2021-2022-1", 1, 80));
        attempts.add(a("ENG101", "2021-2022-1", 1, 85));
        attempts.add(a("POL101", "2021-2022-1", 1, 78));
        attempts.add(a("PHE101", "2021-2022-1", 1, 90));
        attempts.add(a("MATH102", "2021-2022-2", 1, 76));
        attempts.add(a("MATH201", "2021-2022-2", 1, 72));
        attempts.add(a("ENG102", "2021-2022-2", 1, 83));
        attempts.add(a("POL102", "2021-2022-2", 1, 81));
        attempts.add(a("PHE102", "2021-2022-2", 1, 88));
        attempts.add(a("MATH202", "2022-2023-1", 1, 70));
        // 通识选修 6 门 12 学分
        attempts.add(a("GEN101", "2021-2022-2", 1, 84));
        attempts.add(a("GEN102", "2021-2022-2", 1, 77));
        attempts.add(a("GEN103", "2022-2023-1", 1, 91));
        attempts.add(a("GEN104", "2022-2023-1", 1, 80));
        attempts.add(a("GEN105", "2022-2023-2", 1, 75));
        attempts.add(a("GEN106", "2022-2023-2", 1, 86));
        // 原软件工程专业课程
        attempts.add(a("SE101", "2021-2022-1", 1, 88));
        attempts.add(a("SE201", "2021-2022-2", 1, 76));
        attempts.add(a("SE103", "2021-2022-2", 1, 73));
        attempts.add(a("SE301", "2022-2023-1", 1, 82));
        attempts.add(a("SE302", "2022-2023-1", 1, 79));
        attempts.add(a("SE303", "2022-2023-2", 1, 74));
        attempts.add(a("SE304", "2022-2023-2", 1, 71));
        attempts.add(a("SE401", "2023-2024-1", 1, 85));
        attempts.add(a("SE399", "2023-2024-1", 1, 68));

        TransferRecord transfer = new TransferRecord("T001", student.id(), "SE", "CS",
                "2022-2023-1", 1, true, "大一结束申请转入计算机科学与技术专业");

        List<SubstitutionRule> rules = List.of(
                new SubstitutionRule("R01", "SE101", "CS101", null, null, "PLAN_CS_2021", true,
                        "程序设计类课程内容相当"),
                new SubstitutionRule("R02", "SE201", "CS201", null, null, "PLAN_CS_2021", true,
                        "数据结构课程对照"),
                new SubstitutionRule("R03", "SE103", "CS202", null, null, "PLAN_CS_2021", true,
                        "硬件基础对照组成原理"),
                new SubstitutionRule("R04", "SE301", null, "MAJ_ELEC", null, "PLAN_CS_2021", true,
                        "软件工程导论认定为专业选修学分"),
                new SubstitutionRule("R05", "SE302", "CS301", null, null, "PLAN_CS_2021", true,
                        "数据库课程对照"),
                new SubstitutionRule("R06", "SE303", "CS203", null, null, "PLAN_CS_2021", true,
                        "操作系统课程对照"),
                new SubstitutionRule("R07", "SE304", "CS204", null, null, "PLAN_CS_2021", true,
                        "计算机网络课程对照"),
                new SubstitutionRule("R08", "SE401", "CSP901", null, null, "PLAN_CS_2021", true,
                        "工程实践对照专业实习"),
                // 口径不明且无正式审批：服务不得擅自认定
                new SubstitutionRule("R99", "SE399", null, "MAJ_ELEC", null, "PLAN_CS_2021", false,
                        "专题课抵选修，规则尚在审批"));

        return new StudentCase(student, new StudentTranscript(student.id(), attempts),
                List.of(transfer), List.of(), rules);
    }

    private static StudentCase zhaoMinor() {
        Student student = new Student("S2021004", "赵辅修", 2021, "CS");
        List<GradeAttempt> attempts = new ArrayList<>();
        for (CourseSlot slot : csPlan2021().allSlots()) {
            attempts.add(a(slot.alternativeCourseCodes().get(0), "2022-2023-1", 1, 80));
        }
        for (String code : List.of("GEN101", "GEN102", "GEN103", "GEN104", "GEN105", "GEN106", "GEN107", "GEN108")) {
            attempts.add(a(code, "2022-2023-2", 1, 83));
        }
        // 主修专业选修 8 学分
        attempts.add(a("CSE501", "2023-2024-1", 1, 81));
        attempts.add(a("CSE503", "2023-2024-1", 1, 78));
        attempts.add(a("CSE505", "2023-2024-2", 1, 84));
        attempts.add(a("CSE508", "2023-2024-2", 1, 77));
        // 辅修 7 门 × 2 = 14 学分
        for (String code : List.of("MIN001", "MIN002", "MIN003", "MIN004", "MIN005", "MIN006", "MIN007")) {
            attempts.add(a(code, "2022-2023-2", 1, 70 + (code.hashCode() & 18)));
        }
        return new StudentCase(student, new StudentTranscript(student.id(), attempts));
    }

    private static StudentCase sunPlanSwitch() {
        Student student = new Student("S2020005", "孙换版", 2020, "CS");
        List<GradeAttempt> attempts = List.of(
                a("CS100", "2020-2021-1", 1, 80),
                a("CS200", "2020-2021-2", 1, 75),
                a("CS300", "2021-2022-1", 1, 82));
        PlanSwitchRecord switchRecord = new PlanSwitchRecord("SW001", student.id(),
                "PLAN_CS_2020", "PLAN_CS_2021", "2022-2023-1", 1, true,
                "2021版培养方案修订，申请按新版本审核毕业");
        List<SubstitutionRule> rules = List.of(
                new SubstitutionRule("R10", "CS100", "CS101", null, null, "PLAN_CS_2021", true,
                        "2020版导论对照2021版程序设计基础"),
                new SubstitutionRule("R11", "CS200", "CS201", null, null, "PLAN_CS_2021", true,
                        "2020版数据结构对照2021版数据结构"),
                new SubstitutionRule("R12", "CS300", "CS203", null, null, "PLAN_CS_2021", true,
                        "2020版操作系统对照2021版操作系统"));
        return new StudentCase(student, new StudentTranscript(student.id(), attempts),
                List.of(), List.of(switchRecord), rules);
    }

    private static GradeAttempt a(String courseCode, String term, int sequence, int score) {
        return new GradeAttempt(courseCode, term, sequence, score, AttemptKind.NORMAL);
    }
}
