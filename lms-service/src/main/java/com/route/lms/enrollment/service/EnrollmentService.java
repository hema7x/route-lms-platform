package com.route.lms.enrollment.service;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.common.dto.PageQuery;
import com.route.lms.common.dto.PageResponse;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.entity.Course;
import com.route.lms.enrollment.dto.EnrollmentResponse;
import com.route.lms.enrollment.dto.MyEnrollmentResponse;
import com.route.lms.enrollment.dto.RosterEntryResponse;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.event.EnrollmentConfirmed;
import com.route.lms.enrollment.repository.CountById;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.enrollment.repository.LessonProgressRepository;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.payment.entity.PaymentStatus;
import com.route.lms.payment.repository.PaymentRepository;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final LessonProgressRepository lessonProgress;
    private final PaymentRepository payments;
    private final CohortService cohortService;
    private final UserRepository users;
    private final ApplicationEventPublisher events;
    private final NotificationService notifications;

    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 1)
    @Transactional
    public EnrollmentResponse enroll(Long cohortId, Long studentId) {
        Cohort cohort = cohortService.getForEnrollment(cohortId);
        requireCanJoin(cohort, studentId);
        if (cohort.getCourse().getPrice().signum() > 0) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED",
                    "Pay for this course and send the receipt first");
        }
        return join(cohort, studentId);
    }

    @Transactional
    public EnrollmentResponse enrollPaid(Long cohortId, Long studentId) {
        Cohort cohort = cohortService.getForEnrollment(cohortId);
        cohortService.requireNotEnded(cohort);
        if (enrollments.existsByStudentIdAndCohortId(studentId, cohortId)) {
            throw alreadyEnrolled();
        }
        return join(cohort, studentId);
    }

    public void requireCanJoin(Cohort cohort, Long studentId) {
        if (cohort.getStatus() != CohortStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_NOT_OPEN", "This cohort is not open for enrollment");
        }
        if (enrollments.existsByStudentIdAndCohortId(studentId, cohort.getId())) {
            throw alreadyEnrolled();
        }
        Course prerequisite = cohort.getCourse().getPrerequisite();
        if (prerequisite != null && !enrollments.existsByStudentIdAndCohortCourseIdAndStatus(
                studentId, prerequisite.getId(), EnrollmentStatus.PASSED)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PREREQUISITE_NOT_MET",
                    "You must pass the prerequisite course first");
        }
        if (enrollments.countByCohortIdAndStatus(cohort.getId(), EnrollmentStatus.ACTIVE)
                + payments.countByCohortIdAndStatus(cohort.getId(), PaymentStatus.PENDING) >= cohort.getCapacity()) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_FULL", "This cohort has no free seats");
        }
    }

    private EnrollmentResponse join(Cohort cohort, Long studentId) {
        User student = users.findById(studentId).orElseThrow();
        Enrollment enrollment = save(Enrollment.builder().student(student).cohort(cohort).build());
        events.publishEvent(new EnrollmentConfirmed(enrollment.getId(), student.getFullName(),
                student.getEmail(), cohort.getCourse().getTitle(), cohort.getName()));
        notifications.send(cohort.getCourse().getInstructor(), NotificationType.OTHER,
                student.getFullName() + " joined " + cohort.getCourse().getTitle() + ".", "/groups/" + cohort.getId());
        return EnrollmentResponse.from(enrollment);
    }

    @Transactional
    public void withdraw(Long enrollmentId, Long studentId) {
        Enrollment enrollment = enrollments.findWithCohortById(enrollmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ENROLLMENT_NOT_FOUND",
                        "Enrollment not found"));
        if (!enrollment.getStudent().getId().equals(studentId)) {
            throw new AccessDeniedException("Not the student of enrollment " + enrollmentId);
        }
        if (enrollment.getCohort().getStatus() == CohortStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_COMPLETED",
                    "You cannot withdraw from a completed cohort");
        }
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "ENROLLMENT_NOT_ACTIVE", "This enrollment is not active");
        }
        enrollment.setStatus(EnrollmentStatus.WITHDRAWN);
    }

    @Transactional(readOnly = true)
    public List<MyEnrollmentResponse> mine(Long studentId) {
        Map<Long, Long> completed = toMap(lessonProgress.countCompletedByEnrollment(studentId));
        Map<Long, Long> lessons = toMap(lessonProgress.countLessonsByCourse(studentId));
        return enrollments.findByStudentIdOrderByEnrolledAtDescIdDesc(studentId).stream()
                .map(enrollment -> MyEnrollmentResponse.from(enrollment, Progress.percent(
                        completed.getOrDefault(enrollment.getId(), 0L),
                        lessons.getOrDefault(enrollment.getCohort().getCourse().getId(), 0L))))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<RosterEntryResponse> roster(Long cohortId, PageQuery page, AuthenticatedUser user) {
        Cohort cohort = cohortService.get(cohortId);
        if (!user.canManageCourseOf(cohort.getCourse().getInstructor().getId())) {
            throw new AccessDeniedException("Not the instructor of cohort " + cohortId);
        }
        Sort byName = Sort.by("student.fullName", "id");
        return PageResponse.from(enrollments
                .findByCohortIdAndStatusNot(cohortId, EnrollmentStatus.WITHDRAWN, page.sortedBy(byName))
                .map(RosterEntryResponse::from));
    }

    private Enrollment save(Enrollment enrollment) {
        try {
            return enrollments.saveAndFlush(enrollment);
        } catch (DataIntegrityViolationException e) {
            throw alreadyEnrolled();
        }
    }

    private static Map<Long, Long> toMap(List<CountById> counts) {
        return counts.stream().collect(Collectors.toMap(CountById::id, CountById::count));
    }

    private static ApiException alreadyEnrolled() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_ENROLLED",
                "You already have an enrollment in this cohort");
    }
}
