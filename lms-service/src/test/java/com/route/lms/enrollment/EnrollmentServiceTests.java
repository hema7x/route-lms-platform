package com.route.lms.enrollment;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.entity.Course;
import com.route.lms.enrollment.dto.EnrollmentResponse;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.event.EnrollmentConfirmed;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.enrollment.repository.LessonProgressRepository;
import com.route.lms.enrollment.service.EnrollmentService;
import com.route.lms.enrollment.service.Progress;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.payment.entity.PaymentStatus;
import com.route.lms.payment.repository.PaymentRepository;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EnrollmentServiceTests {

    private static final long STUDENT = 1L;
    private static final long COHORT = 2L;
    private static final long PREREQUISITE = 3L;

    @Mock EnrollmentRepository enrollments;
    @Mock LessonProgressRepository lessonProgress;
    @Mock PaymentRepository payments;
    @Mock CohortService cohortService;
    @Mock UserRepository users;
    @Mock ApplicationEventPublisher events;
    @Mock NotificationService notifications;
    @InjectMocks EnrollmentService service;

    private Cohort cohort;

    @BeforeEach
    void setUp() {
        Course course = Course.builder().id(4L).title("Spring Boot")
                .prerequisite(Course.builder().id(PREREQUISITE).build()).build();
        cohort = Cohort.builder().id(COHORT).name("Feb 2027").course(course).capacity(2).build();
        when(cohortService.getForEnrollment(COHORT)).thenReturn(cohort);
        when(users.findById(STUDENT))
                .thenReturn(Optional.of(User.builder().id(STUDENT).fullName("Sara Ali").email("sara@example.test").build()));
        when(enrollments.saveAndFlush(any())).thenAnswer(call -> {
            Enrollment saved = call.getArgument(0);
            saved.setId(9L);
            return saved;
        });
        alreadyEnrolled(false);
        passedPrerequisite(true);
        activeEnrollments(1);
    }

    @Test
    void enrollsAndPublishesTheEvent() {
        EnrollmentResponse response = service.enroll(COHORT, STUDENT);

        assertThat(response.id()).isEqualTo(9L);
        assertThat(response.status()).isEqualTo(EnrollmentStatus.ACTIVE);
        verify(events).publishEvent(new EnrollmentConfirmed(9L, "Sara Ali", "sara@example.test", "Spring Boot", "Feb 2027"));
    }

    @Test
    void rule1CohortMustBeOpen() {
        cohort.setStatus(CohortStatus.IN_PROGRESS);
        alreadyEnrolled(true);
        passedPrerequisite(false);
        activeEnrollments(2);
        assertRejected(HttpStatus.CONFLICT, "COHORT_NOT_OPEN");
    }

    @Test
    void rule2StudentMustNotBeEnrolledAlready() {
        alreadyEnrolled(true);
        passedPrerequisite(false);
        activeEnrollments(2);
        assertRejected(HttpStatus.CONFLICT, "ALREADY_ENROLLED");
    }

    @Test
    void rule3PrerequisiteMustBePassed() {
        passedPrerequisite(false);
        activeEnrollments(2);
        assertRejected(HttpStatus.UNPROCESSABLE_ENTITY, "PREREQUISITE_NOT_MET");
    }

    @Test
    void rule4CohortMustHaveAFreeSeat() {
        activeEnrollments(2);
        assertRejected(HttpStatus.CONFLICT, "COHORT_FULL");
    }

    @Test
    void aWaitingPaymentHoldsASeat() {
        when(payments.countByCohortIdAndStatus(COHORT, PaymentStatus.PENDING)).thenReturn(1L);
        assertRejected(HttpStatus.CONFLICT, "COHORT_FULL");
    }

    @Test
    void aPaidCourseCannotBeJoinedDirectly() {
        cohort.getCourse().setPrice(new BigDecimal("500"));
        assertRejected(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED");
    }

    @Test
    void courseWithoutPrerequisiteSkipsRule3() {
        cohort.getCourse().setPrerequisite(null);
        passedPrerequisite(false);
        assertThat(service.enroll(COHORT, STUDENT).id()).isEqualTo(9L);
    }

    @Test
    void progressIsRoundedToAWholeNumber() {
        assertThat(Progress.percent(1, 3)).isEqualTo(33);
        assertThat(Progress.percent(2, 3)).isEqualTo(67);
        assertThat(Progress.percent(1, 8)).isEqualTo(13);
        assertThat(Progress.percent(0, 0)).isZero();
    }

    private void assertRejected(HttpStatus status, String code) {
        assertThatThrownBy(() -> service.enroll(COHORT, STUDENT))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(status);
                    assertThat(e.getCode()).isEqualTo(code);
                });
        verify(enrollments, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    private void alreadyEnrolled(boolean value) {
        when(enrollments.existsByStudentIdAndCohortId(STUDENT, COHORT)).thenReturn(value);
    }

    private void passedPrerequisite(boolean value) {
        when(enrollments.existsByStudentIdAndCohortCourseIdAndStatus(STUDENT, PREREQUISITE, EnrollmentStatus.PASSED))
                .thenReturn(value);
    }

    private void activeEnrollments(long count) {
        when(enrollments.countByCohortIdAndStatus(COHORT, EnrollmentStatus.ACTIVE)).thenReturn(count);
    }
}
