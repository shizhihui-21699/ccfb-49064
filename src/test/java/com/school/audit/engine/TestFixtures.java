package com.school.audit.engine;

import com.school.audit.catalog.CourseCatalog;
import com.school.audit.model.Course;
import com.school.audit.model.CourseCategory;
import com.school.audit.model.CourseSlot;
import com.school.audit.model.Credits;
import com.school.audit.model.ElectivePool;
import com.school.audit.model.PlanModule;
import com.school.audit.model.TrainingPlan;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 单元测试共用的精简学校主数据：一个 CS 2021 方案 + 转专业旧课/公共课族/辅修课程。 */
final class TestFixtures {

    static final String PLAN_CS_2021 = "P_CS_2021";
    static final String PLAN_CS_2020 = "P_CS_2020";
    static final String PLAN_SE_2021 = "P_SE_2021";

    private TestFixtures() {
    }

    static CourseCatalog catalog() {
        List<Course> courses = new ArrayList<>();
        courses.add(new Course("A", "必修甲", 4.0, CourseCategory.MAJOR_REQUIRED));
        courses.add(new Course("B", "限选乙", 3.0, CourseCategory.MAJOR_REQUIRED));
        courses.add(new Course("B2", "限选乙(荣誉)", 3.0, CourseCategory.MAJOR_REQUIRED));
        courses.add(new Course("MATH1", "高等数学", 5.0, CourseCategory.PUBLIC_BASIC, "CALC"));
        courses.add(new Course("E1", "选修1", 2.0, CourseCategory.MAJOR_ELECTIVE));
        courses.add(new Course("E2", "选修2", 3.0, CourseCategory.MAJOR_ELECTIVE));
        courses.add(new Course("E3", "选修3", 4.0, CourseCategory.MAJOR_ELECTIVE));
        courses.add(new Course("E4", "选修4", 2.0, CourseCategory.MAJOR_ELECTIVE));
        for (int i = 1; i <= 6; i++) {
            courses.add(new Course("M" + i, "辅修" + i, 2.0, CourseCategory.MINOR));
        }
        courses.add(new Course("O1", "旧专业必修", 4.0, CourseCategory.MAJOR_BASIC));
        courses.add(new Course("OLDMATH", "旧版高等数学", 5.0, CourseCategory.PUBLIC_BASIC, "CALC"));
        courses.add(new Course("WEIRD", "口径不明专题", 2.0, CourseCategory.MAJOR_ELECTIVE));
        return new CourseCatalog(courses);
    }

    /** CS 2021 精简方案：REQ(7) = A(4) + B/B2 二选一(3)；PUB(5) = MATH1；ELEC(6) = E1..E4 池。总 18。 */
    static TrainingPlan csPlan2021() {
        CourseSlot slotA = new CourseSlot("S_A", "REQ", "必修甲", "A");
        CourseSlot slotB = new CourseSlot("S_B", "REQ", "限选乙（B/B2 任选其一）", List.of("B", "B2"));
        PlanModule req = new PlanModule("REQ", "专业必修模块", PlanModule.ModuleKind.MAJOR_REQUIRED,
                Credits.of(7), List.of(slotA, slotB), List.of());

        CourseSlot slotMath = new CourseSlot("S_MATH", "PUB", "高等数学", "MATH1");
        PlanModule pub = new PlanModule("PUB", "公共基础模块", PlanModule.ModuleKind.PUBLIC,
                Credits.of(5), List.of(slotMath), List.of());

        ElectivePool pool = new ElectivePool("POOL_E", "ELEC", "专业选修池",
                Set.of("E1", "E2", "E3", "E4"));
        PlanModule elec = new PlanModule("ELEC", "专业选修模块", PlanModule.ModuleKind.ELECTIVE,
                Credits.of(6), List.of(), List.of(pool));

        return new TrainingPlan(PLAN_CS_2021, "CS", "计算机科学与技术", "2021版", 2021,
                Credits.of(18), List.of(pub, req, elec));
    }

    static TrainingPlan csPlan2020() {
        PlanModule base = new PlanModule("OLD", "旧版基础", PlanModule.ModuleKind.MAJOR_BASIC,
                Credits.of(1), List.of(new CourseSlot("OLD_A", "OLD", "旧课", "A")), List.of());
        return new TrainingPlan(PLAN_CS_2020, "CS", "计算机科学与技术", "2020版", 2020,
                Credits.of(1), List.of(base));
    }

    static TrainingPlan sePlan2021() {
        PlanModule base = new PlanModule("SE_BASE", "软件工程基础", PlanModule.ModuleKind.MAJOR_BASIC,
                Credits.of(4), List.of(new CourseSlot("SE_O1", "SE_BASE", "旧专业必修", "O1")), List.of());
        return new TrainingPlan(PLAN_SE_2021, "SE", "软件工程", "2021版", 2021,
                Credits.of(4), List.of(base));
    }
}
