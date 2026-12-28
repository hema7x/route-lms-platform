package com.route.lms.assignment.service;

import com.route.lms.assignment.dto.GradeRequest;
import com.route.lms.assignment.dto.SubmissionResponse;
import com.route.lms.assignment.dto.SubmitRequest;
import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;
import com.route.lms.assignment.policy.LatePolicyFactory;
import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.assignment.repository.SubmissionRepository;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SubmissionService {

    private final SubmissionRepository submissions;
    private final AssignmentRepository assignments;
    private final EnrollmentRepository enrollments;
    private final UserRepository users;
    private final CohortService cohortService;
    private final LatePolicyFactory latePolicies;

    @Transactional
    public SubmissionResponse submit(Long assignmentId, SubmitRequest request, Long studentId) {
        Assignment assignment = assignments.findWithCohortById(assignmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND",
                        "Assignment not found"));
        if (!enrollments.existsByStudentIdAndCohortIdAndStatus(studentId, assignment.getCohort().getId(),
                EnrollmentStatus.ACTIVE)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_ENROLLED",
                    "You need an active enrollment in this cohort");
        }
        cohortService.requireNotEnded(assignment.getCohort());
        if (submissions.existsByAssignmentIdAndStudentId(assignmentId, studentId)) {
            throw alreadySubmitted();
        }
        LocalDateTime now = LocalDateTime.now();
        boolean late = now.isAfter(assignment.getDueAt());
        if (late) {
            latePolicies.get(assignment.getLatePolicy()).checkLateSubmission();
        }
        Submission submission = Submission.builder().assignment(assignment)
                .student(users.findById(studentId).orElseThrow())
                .content(request.content()).submittedAt(now).late(late).build();
        try {
            return SubmissionResponse.forStudent(submissions.saveAndFlush(submission));
        } catch (DataIntegrityViolationException e) {
            // The same student sent two requests at once; the unique constraint stopped one.
            throw alreadySubmitted();
        }
    }

    /** Can be repeated to correct a grade, until the cohort ends. */
    @Transactional
    public SubmissionResponse grade(Long id, GradeRequest request, Long instructorId) {
        Submission submission = submissions.findWithCourseById(id)
                .filter(s -> instructorOf(s).equals(instructorId))
                .orElseThrow(SubmissionService::notFound);
        Assignment assignment = submission.getAssignment();
        cohortService.requireNotEnded(assignment.getCohort());
        BigDecimal score = request.score();
        if (score.compareTo(BigDecimal.valueOf(assignment.getMaxScore())) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SCORE_TOO_HIGH",
                    "The score must be between 0 and " + assignment.getMaxScore());
        }
        submission.setScore(score);
        submission.setFinalScore(submission.isLate()
                ? latePolicies.get(assignment.getLatePolicy()).penalize(score, assignment)
                : score);
        submission.setFeedback(request.feedback());
        submission.setStatus(SubmissionStatus.GRADED);
        return SubmissionResponse.from(submission);
    }

    /** Others get 404, not 403, so they cannot learn that the submission exists. */
    @Transactional(readOnly = true)
    public SubmissionResponse view(Long id, AuthenticatedUser user) {
        Submission submission = submissions.findWithCourseById(id).orElseThrow(SubmissionService::notFound);
        if (submission.getStudent().getId().equals(user.id())) {
            return SubmissionResponse.forStudent(submission);
        }
        if (user.canManageCourseOf(instructorOf(submission))) {
            return SubmissionResponse.from(submission);
        }
        throw notFound();
    }

    private static Long instructorOf(Submission submission) {
        return submission.getAssignment().getCohort().getCourse().getInstructor().getId();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "SUBMISSION_NOT_FOUND", "Submission not found");
    }

    private static ApiException alreadySubmitted() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_SUBMITTED",
                "You already submitted this assignment");
    }
}
