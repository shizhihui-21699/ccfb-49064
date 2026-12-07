package com.school.audit.engine;

import com.school.audit.model.AuditPolicy;
import com.school.audit.model.AuditWarning;
import com.school.audit.model.Course;
import com.school.audit.model.CourseCategory;
import com.school.audit.model.Credits;
import com.school.audit.model.SubstitutionCreditBasis;
import com.school.audit.model.SubstitutionRule;
import com.school.audit.model.StudentCase;
import com.school.audit.model.TrainingPlan;
import com.school.audit.catalog.CourseCatalog;
import com.school.audit.result.AdoptedGrade;
import com.school.audit.result.CourseRecognition;
import com.school.audit.result.MappingBasis;
import com.school.audit.result.UnrecognizedCourse;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 认定结果：已认定课程 + 待人工认定课程 + 认定阶段告警。 */
public record RecognitionOutcome(
        List<CourseRecognition> recognitions,
        List<UnrecognizedCourse> pending,
        List<AuditWarning> warnings) {
}
