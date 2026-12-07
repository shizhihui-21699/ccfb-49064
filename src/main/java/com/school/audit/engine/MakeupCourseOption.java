package com.school.audit.engine;

import com.school.audit.model.Credits;

/** 补修候选课程（一门可用于凑学分的课）。 */
public record MakeupCourseOption(String code, String name, Credits credits) {
}
