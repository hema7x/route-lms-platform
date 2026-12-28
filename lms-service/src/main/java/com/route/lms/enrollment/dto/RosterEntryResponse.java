package com.route.lms.enrollment.dto;

import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RosterEntryResponse(Long enrollmentId, Long studentId, String studentName, String studentEmail,
                                  EnrollmentStatus status, BigDecimal finalGrade, LocalDateTime enrolledAt) {

    public static RosterEntryResponse from(Enrollment enrollment) {
        var student = enrollment.getStudent();
        return new RosterEntryResponse(enrollment.getId(), student.getId(), student.getFullName(),
                student.getEmail(), enrollment.getStatus(), enrollment.getFinalGrade(), enrollment.getEnrolledAt());
    }
}
