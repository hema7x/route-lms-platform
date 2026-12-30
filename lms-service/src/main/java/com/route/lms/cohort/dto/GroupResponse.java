package com.route.lms.cohort.dto;

import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.user.dto.PersonResponse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record GroupResponse(Long id, Long courseId, String courseTitle, String art, String name, String meets,
                            LocalDate startDate, LocalDate endDate, Integer capacity, CohortStatus status,
                            PersonResponse instructor, String instructorEmail, long students, long taken,
                            Long enrollmentId, EnrollmentStatus enrollmentStatus, boolean accessActive, long unread,
                            LastMessage lastMessage, List<PersonResponse> people) {

    public record LastMessage(Long authorId, String authorName, String text, LocalDateTime createdAt) {
    }
}
