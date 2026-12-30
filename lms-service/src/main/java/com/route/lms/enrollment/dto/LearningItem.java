package com.route.lms.enrollment.dto;

import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.user.dto.PersonResponse;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LearningItem(Long enrollmentId, Long cohortId, String cohortName, CohortStatus cohortStatus,
                           LocalDate startDate, Long courseId, String courseTitle, String art, PersonResponse instructor,
                           EnrollmentStatus status, boolean accessActive, int completed, int lessons,
                           int progressPercent, Long nextLessonId, String nextLessonTitle, BigDecimal finalGrade,
                           String certificateCode) {
}
