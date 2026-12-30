package com.route.lms.enrollment.dto;

import com.route.lms.user.dto.PersonResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record StudentPageResponse(PersonResponse student, String email, String phone, String bio,
                                  List<StudentEntry> enrollments, List<Work> work) {

    public record Work(Long submissionId, Long assignmentId, String title, LocalDateTime submittedAt,
                       BigDecimal finalScore, int maxScore) {
    }
}
