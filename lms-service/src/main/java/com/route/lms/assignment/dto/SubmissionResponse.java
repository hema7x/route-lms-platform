package com.route.lms.assignment.dto;

import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SubmissionResponse(Long id, Long assignmentId, Long studentId, String studentName, String content,
                                 LocalDateTime submittedAt, boolean late, SubmissionStatus status, BigDecimal score,
                                 BigDecimal finalScore, String feedback, String aiFeedbackDraft) {

    public static SubmissionResponse from(Submission submission) {
        return build(submission, submission.getAiFeedbackDraft());
    }

    public static SubmissionResponse forStudent(Submission submission) {
        return build(submission, null);
    }

    private static SubmissionResponse build(Submission submission, String aiFeedbackDraft) {
        return new SubmissionResponse(submission.getId(), submission.getAssignment().getId(),
                submission.getStudent().getId(), submission.getStudent().getFullName(), submission.getContent(),
                submission.getSubmittedAt(), submission.isLate(), submission.getStatus(), submission.getScore(),
                submission.getFinalScore(), submission.getFeedback(), aiFeedbackDraft);
    }
}
