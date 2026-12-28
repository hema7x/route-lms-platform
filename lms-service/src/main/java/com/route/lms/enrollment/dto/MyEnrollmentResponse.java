package com.route.lms.enrollment.dto;

import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MyEnrollmentResponse(Long id, Long cohortId, String cohortName, Long courseId, String courseTitle,
                                   EnrollmentStatus status, int progressPercent, BigDecimal finalGrade,
                                   LocalDateTime enrolledAt) {

    public static MyEnrollmentResponse from(Enrollment enrollment, int progressPercent) {
        var cohort = enrollment.getCohort();
        return new MyEnrollmentResponse(enrollment.getId(), cohort.getId(), cohort.getName(),
                cohort.getCourse().getId(), cohort.getCourse().getTitle(), enrollment.getStatus(), progressPercent,
                enrollment.getFinalGrade(), enrollment.getEnrolledAt());
    }
}
