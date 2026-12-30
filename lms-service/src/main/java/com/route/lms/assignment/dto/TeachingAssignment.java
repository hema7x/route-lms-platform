package com.route.lms.assignment.dto;

import java.time.LocalDateTime;

public record TeachingAssignment(Long id, String title, Long cohortId, String cohortName, String courseTitle,
                                 String art, Integer maxScore, LocalDateTime dueAt, AssignmentStats stats) {
}
