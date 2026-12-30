package com.route.lms.assignment.dto;

import com.route.lms.assignment.entity.LatePolicy;
import com.route.lms.assignment.entity.SubmissionStatus;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.file.dto.FileResponse;
import com.route.lms.user.dto.PersonResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AssignmentPageResponse(Long id, Long cohortId, String cohortName, CohortStatus cohortStatus, Long courseId,
                                     String courseTitle, String instructorName, String title, String description,
                                     Integer maxScore, LocalDateTime dueAt, LatePolicy latePolicy,
                                     Integer penaltyPercent, FileResponse file, boolean canSubmit,
                                     SubmissionResponse mySubmission, AssignmentStats stats, List<String> missing,
                                     List<SubmissionRow> submissions) {

    public record SubmissionRow(Long id, PersonResponse student, LocalDateTime submittedAt, boolean late,
                                SubmissionStatus status, BigDecimal finalScore, boolean draftReady) {
    }
}
