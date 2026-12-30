package com.route.lms.assignment.service;

import com.route.lms.assignment.dto.AssignmentPageResponse;
import com.route.lms.assignment.dto.AssignmentStats;
import com.route.lms.assignment.dto.StudentAssignment;
import com.route.lms.assignment.dto.SubmissionResponse;
import com.route.lms.assignment.dto.TeachingAssignment;
import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.assignment.repository.SubmissionRepository;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.service.CohortAccess;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseArt;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.CountById;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.file.service.FileLinks;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AssignmentBoardService {

    private final AssignmentRepository assignments;
    private final SubmissionRepository submissions;
    private final EnrollmentRepository enrollments;
    private final CohortAccess access;
    private final FileLinks links;

    @Transactional(readOnly = true)
    public List<StudentAssignment> ofStudent(Long studentId) {
        Map<Long, Enrollment> joined = enrollments.findLearning(studentId).stream()
                .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN)
                .collect(Collectors.toMap(e -> e.getCohort().getId(), Function.identity()));
        if (joined.isEmpty()) {
            return List.of();
        }
        Map<Long, Submission> mine = submissions.findByStudentId(studentId).stream()
                .collect(Collectors.toMap(s -> s.getAssignment().getId(), Function.identity()));
        return assignments.findByCohortIdInOrderByDueAtAsc(joined.keySet()).stream().map(assignment -> {
            Enrollment enrollment = joined.get(assignment.getCohort().getId());
            Course course = enrollment.getCohort().getCourse();
            Submission submission = mine.get(assignment.getId());
            return new StudentAssignment(assignment.getId(), assignment.getTitle(), enrollment.getCohort().getId(),
                    enrollment.getCohort().getName(), course.getTitle(), CourseArt.of(course),
                    assignment.getMaxScore(), assignment.getDueAt(),
                    enrollment.getStatus() == EnrollmentStatus.ACTIVE && enrollment.isAccessActive(),
                    submission == null ? null : submission.getId(),
                    submission == null ? null : submission.getStatus(),
                    submission == null ? null : submission.getFinalScore());
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<TeachingAssignment> ofInstructor(Long instructorId) {
        List<Assignment> all = assignments.findTaughtBy(instructorId);
        if (all.isEmpty()) {
            return List.of();
        }
        Map<Long, List<Submission>> work = submissions
                .findByAssignmentIdIn(all.stream().map(Assignment::getId).toList()).stream()
                .collect(Collectors.groupingBy(s -> s.getAssignment().getId()));
        Map<Long, Long> members = CountById.toMap(enrollments.countByCohort(
                all.stream().map(a -> a.getCohort().getId()).collect(Collectors.toSet()),
                List.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.PASSED, EnrollmentStatus.FAILED)));
        return all.stream().map(a -> new TeachingAssignment(a.getId(), a.getTitle(), a.getCohort().getId(),
                a.getCohort().getName(), a.getCohort().getCourse().getTitle(), CourseArt.of(a.getCohort().getCourse()),
                a.getMaxScore(), a.getDueAt(), stats(work.getOrDefault(a.getId(), List.of()),
                members.getOrDefault(a.getCohort().getId(), 0L).intValue()))).toList();
    }

    @Transactional(readOnly = true)
    public AssignmentPageResponse page(Long id, AuthenticatedUser user) {
        Assignment assignment = assignments.findWithCourseById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND",
                        "Assignment not found"));
        Cohort cohort = access.member(assignment.getCohort().getId(), user);
        Course course = cohort.getCourse();
        boolean manager = user.canManageCourseOf(course.getInstructor().getId());
        SubmissionResponse mine = null;
        boolean canSubmit = false;
        AssignmentStats stats = null;
        List<String> missing = null;
        List<AssignmentPageResponse.SubmissionRow> rows = null;
        if (manager) {
            List<Submission> work = submissions.findByAssignmentIdIn(List.of(id));
            List<Enrollment> members = enrollments.findRoster(cohort.getId()).stream()
                    .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN).toList();
            Set<Long> sent = work.stream().map(s -> s.getStudent().getId()).collect(Collectors.toSet());
            stats = stats(work, members.size());
            missing = members.stream().map(Enrollment::getStudent).filter(s -> !sent.contains(s.getId()))
                    .map(User::getFullName).toList();
            rows = work.stream()
                    .sorted(Comparator.comparing((Submission s) -> s.getFinalScore() != null)
                            .thenComparing(Submission::getSubmittedAt))
                    .map(s -> new AssignmentPageResponse.SubmissionRow(s.getId(),
                            PersonResponse.from(s.getStudent()), s.getSubmittedAt(), s.isLate(), s.getStatus(),
                            s.getFinalScore(), s.getAiFeedbackDraft() != null))
                    .toList();
        } else {
            Submission submission = submissions.findByAssignmentIdAndStudentId(id, user.id()).orElse(null);
            mine = submission == null ? null
                    : SubmissionResponse.forStudent(submission, links.link(submission.getFile()));
            canSubmit = submission == null && cohort.getStatus() != CohortStatus.COMPLETED
                    && cohort.getStatus() != CohortStatus.CANCELLED
                    && enrollments.existsByStudentIdAndCohortIdAndStatus(user.id(), cohort.getId(),
                    EnrollmentStatus.ACTIVE);
        }
        return new AssignmentPageResponse(id, cohort.getId(), cohort.getName(), cohort.getStatus(), course.getId(),
                course.getTitle(), course.getInstructor().getFullName(), assignment.getTitle(),
                assignment.getDescription(), assignment.getMaxScore(), assignment.getDueAt(),
                assignment.getLatePolicy(), assignment.getPenaltyPercent(), links.link(assignment.getFile()),
                canSubmit, mine, stats, missing, rows);
    }

    static AssignmentStats stats(List<Submission> work, int members) {
        List<Submission> graded = work.stream().filter(s -> s.getFinalScore() != null)
                .sorted(Comparator.comparing(Submission::getFinalScore)).toList();
        int count = graded.size();
        if (count == 0) {
            return new AssignmentStats(members, work.size(), work.size(), null, null, null, null, null, null);
        }
        BigDecimal sum = graded.stream().map(Submission::getFinalScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal upper = graded.get(count / 2).getFinalScore();
        BigDecimal lower = graded.get((count - 1) / 2).getFinalScore();
        Submission best = graded.getLast();
        Submission worst = graded.getFirst();
        return new AssignmentStats(members, work.size(), work.size() - count,
                sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP),
                upper.add(lower).divide(BigDecimal.TWO, 2, RoundingMode.HALF_UP),
                best.getFinalScore(), best.getStudent().getFullName(),
                worst.getFinalScore(), worst.getStudent().getFullName());
    }
}
