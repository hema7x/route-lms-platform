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
import com.route.lms.file.service.FileLinks;
import com.route.lms.file.service.FileService;
import com.route.lms.lesson.service.LessonAccess;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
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
    private final FileService files;
    private final FileLinks links;
    private final NotificationService notifications;

    @Transactional
    public SubmissionResponse submit(Long assignmentId, SubmitRequest request, Long studentId) {
        Assignment assignment = assignments.findWithCohortById(assignmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND",
                        "Assignment not found"));
        LessonAccess.requireNotPaused(enrollments
                .findByStudentIdAndCohortId(studentId, assignment.getCohort().getId())
                .filter(enrollment -> enrollment.getStatus() == EnrollmentStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "NOT_ENROLLED",
                        "You need an active enrollment in this cohort")));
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
                .content(request.text()).submittedAt(now).late(late)
                .file(files.claim(request.fileId(), studentId)).build();
        try {
            submissions.saveAndFlush(submission);
        } catch (DataIntegrityViolationException e) {
            throw alreadySubmitted();
        }
        notifications.send(assignment.getCohort().getCourse().getInstructor(), NotificationType.OTHER,
                submission.getStudent().getFullName() + " submitted " + assignment.getTitle() + ".",
                "/assignments/" + assignmentId + "?submission=" + submission.getId());
        return SubmissionResponse.forStudent(submission, links.link(submission.getFile()));
    }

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
        notifications.send(submission.getStudent(), NotificationType.GRADE,
                assignment.getTitle() + " is graded: "
                        + submission.getFinalScore().stripTrailingZeros().toPlainString() + " of "
                        + assignment.getMaxScore() + ".", "/assignments/" + assignment.getId());
        return SubmissionResponse.from(submission, links.link(submission.getFile()));
    }

    @Transactional(readOnly = true)
    public SubmissionResponse view(Long id, AuthenticatedUser user) {
        Submission submission = submissions.findWithCourseById(id).orElseThrow(SubmissionService::notFound);
        if (submission.getStudent().getId().equals(user.id())) {
            return SubmissionResponse.forStudent(submission, links.link(submission.getFile()));
        }
        if (user.canManageCourseOf(instructorOf(submission))) {
            return SubmissionResponse.from(submission, links.link(submission.getFile()));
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
