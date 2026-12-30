package com.route.lms.enrollment.dto;

import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.user.dto.PersonResponse;

import java.math.BigDecimal;

public record StudentEntry(Long enrollmentId, PersonResponse student, String email, Long cohortId, String cohortName,
                           CohortStatus cohortStatus, Long courseId, String courseTitle, EnrollmentStatus status,
                           boolean accessActive, long completed, long lessons, int progressPercent, long submitted,
                           long assignments, BigDecimal finalGrade) {
}
