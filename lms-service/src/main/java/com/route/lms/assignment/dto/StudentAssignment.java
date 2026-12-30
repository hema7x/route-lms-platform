package com.route.lms.assignment.dto;

import com.route.lms.assignment.entity.SubmissionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StudentAssignment(Long id, String title, Long cohortId, String cohortName, String courseTitle, String art,
                                Integer maxScore, LocalDateTime dueAt, boolean accessActive, Long submissionId,
                                SubmissionStatus submissionStatus, BigDecimal finalScore) {
}
