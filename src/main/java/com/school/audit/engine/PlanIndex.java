package com.school.audit.engine;

import com.school.audit.catalog.CourseCatalog;
import com.school.audit.model.Course;
import com.school.audit.model.ElectivePool;
import com.school.audit.model.PlanModule;
import com.school.audit.model.CourseSlot;
import com.school.audit.model.TrainingPlan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 培养方案的查询索引：课程代码/课程族 → 课程槽，课程代码/类别 → 学分池与模块。
 * 一个课程代码可能是多个槽的备选（如"或"关系），因此全部保留。
 */
public final class PlanIndex {

    /** 课程槽引用：槽 id + 所属模块 + 槽本体。 */
    public record SlotRef(String slotId, String moduleCode, CourseSlot slot) {
    }

    private final TrainingPlan plan;
    private final CourseCatalog catalog;
    private final Map<String, CourseSlot> slotById = new LinkedHashMap<>();
    private final Map<String, PlanModule> moduleById = new LinkedHashMap<>();
    private final Map<String, List<SlotRef>> slotRefsByCourseCode = new HashMap<>();
    private final Map<String, List<SlotRef>> slotRefsByFamily = new HashMap<>();
    private final List<ElectivePool> poolsInPlanOrder = new ArrayList<>();

    public PlanIndex(TrainingPlan plan, CourseCatalog catalog) {
        this.plan = plan;
        this.catalog = catalog;
        for (PlanModule module : plan.modules()) {
            moduleById.put(module.code(), module);
            for (CourseSlot slot : module.slots()) {
                slotById.put(slot.id(), slot);
                for (String code : slot.alternativeCourseCodes()) {
                    SlotRef ref = new SlotRef(slot.id(), module.code(), slot);
                    slotRefsByCourseCode.computeIfAbsent(code, k -> new ArrayList<>()).add(ref);
                    catalog.find(code).ifPresent(course -> {
                        if (course.family() != null && !course.family().isBlank()) {
                            slotRefsByFamily
                                    .computeIfAbsent(course.family(), k -> new ArrayList<>())
                                    .add(ref);
                        }
                    });
                }
            }
            poolsInPlanOrder.addAll(module.pools());
        }
    }

    public TrainingPlan plan() {
        return plan;
    }

    public CourseSlot slot(String slotId) {
        return slotById.get(slotId);
    }

    public PlanModule module(String moduleCode) {
        return moduleById.get(moduleCode);
    }

    public List<SlotRef> slotsForCourseCode(String courseCode) {
        return slotRefsByCourseCode.getOrDefault(courseCode, List.of());
    }

    public List<SlotRef> slotsForFamily(String family) {
        return slotRefsByFamily.getOrDefault(family, List.of());
    }

    public List<ElectivePool> poolsInPlanOrder() {
        return poolsInPlanOrder;
    }

    /** 课程代码在方案结构中的归属模块：先课程槽，再显式学分池。 */
    public String moduleForCourseCode(String courseCode) {
        List<SlotRef> refs = slotRefsByCourseCode.get(courseCode);
        if (refs != null && !refs.isEmpty()) {
            return refs.get(0).moduleCode();
        }
        for (ElectivePool pool : poolsInPlanOrder) {
            if (pool.eligibleCourseCodes().contains(courseCode)) {
                return pool.moduleCode();
            }
        }
        return null;
    }

    /** 所有接受该课程的学分池（按方案中出现顺序）。 */
    public List<ElectivePool> poolsAccepting(Course course) {
        List<ElectivePool> result = new ArrayList<>();
        for (ElectivePool pool : poolsInPlanOrder) {
            if (pool.accepts(course)) {
                result.add(pool);
            }
        }
        return result;
    }

    /** 在某槽的备选课程中，找与指定课程族一致的那门课（用于族互认时取目标学分）。 */
    public Course targetCourseForFamily(SlotRef ref, String family) {
        for (String code : ref.slot().alternativeCourseCodes()) {
            Course c = catalog.find(code).orElse(null);
            if (c != null && family.equals(c.family())) {
                return c;
            }
        }
        return catalog.require(ref.slot().alternativeCourseCodes().get(0));
    }
}
