package com.route.lms.assignment.dto;

import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;
import com.route.lms.file.dto.FileResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SubmissionResponse(Long id, Long assignmentId, Long studentId, String studentName, String content,
                                 LocalDateTime submittedAt, boolean late, SubmissionStatus status, BigDecimal score,
                                 BigDecimal finalScore, String feedback, String aiFeedbackDraft,
                                 FileResponse file) {

    public static SubmissionResponse from(Submission submission, FileResponse file) {
        return build(submission, submission.getAiFeedbackDraft(), file);
    }

    public static SubmissionResponse forStudent(Submission submission, FileResponse file) {
        return build(submission, null, file);
    }

    private static SubmissionResponse build(Submission submission, String aiFeedbackDraft, FileResponse file) {
        return new SubmissionResponse(submission.getId(), submission.getAssignment().getId(),
                submission.getStudent().getId(), submission.getStudent().getFullName(), submission.getContent(),
                submission.getSubmittedAt(), submission.isLate(), submission.getStatus(), submission.getScore(),
                submission.getFinalScore(), submission.getFeedback(), aiFeedbackDraft, file);
    }
}
