package com.route.lms;

import com.route.lms.assignment.entity.*;
import com.route.lms.certificate.entity.Certificate;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.course.entity.*;
import com.route.lms.enrollment.entity.*;
import com.route.lms.user.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against the real Oracle schema; every test is rolled back. */
@SpringBootTest
@Transactional
class SchemaTests {

    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    private User student;
    private Course course;
    private Cohort cohort;
    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        User instructor = save(user("test-instructor@example.test", Role.INSTRUCTOR));
        student = save(user("test-student@example.test", Role.STUDENT));
        Tag tag = save(Tag.builder().name("schema-test-tag").build());
        course = Course.builder().title("Schema test course").description("d".repeat(5000))
                .level(CourseLevel.BEGINNER).instructor(instructor).build();
        course.getTags().add(tag);
        course.addLesson(lesson(2));
        course.addLesson(lesson(1));
        save(course);
        cohort = save(cohort(10));
        enrollment = save(Enrollment.builder().student(student).cohort(cohort).build());
        em.flush();
    }

    @Test
    void savesAndReloadsEveryEntity() {
        RefreshToken token = save(RefreshToken.builder().token("schema-test-token").user(student)
                .expiresAt(LocalDateTime.now().plusDays(7)).build());
        LessonProgress progress = save(LessonProgress.builder().enrollment(enrollment)
                .lesson(course.getLessons().iterator().next()).build());
        Assignment assignment = save(assignment(LatePolicy.FIXED_PENALTY, 10));
        Submission submission = save(Submission.builder().assignment(assignment).student(student)
                .content("answer").late(true).score(new BigDecimal("80.50"))
                .finalScore(new BigDecimal("72.45")).build());
        Certificate certificate = save(Certificate.builder().enrollment(enrollment)
                .verificationCode("ABCD1234").finalGrade(new BigDecimal("72.45")).build());
        em.flush();
        em.clear();

        Course loaded = em.find(Course.class, course.getId());
        assertThat(loaded.getStatus()).isEqualTo(CourseStatus.DRAFT);
        assertThat(loaded.getDescription()).hasSize(5000);
        assertThat(loaded.getUpdatedAt()).isNotNull();
        assertThat(loaded.getTags()).hasSize(1);
        assertThat(loaded.getLessons()).extracting(Lesson::getOrderIndex).containsExactly(1, 2);
        assertThat(em.find(RefreshToken.class, token.getId()).isRevoked()).isFalse();
        assertThat(em.find(LessonProgress.class, progress.getId()).getCompletedAt()).isNotNull();
        Submission loadedSubmission = em.find(Submission.class, submission.getId());
        assertThat(loadedSubmission.isLate()).isTrue();
        assertThat(loadedSubmission.getFinalScore()).isEqualByComparingTo("72.45");
        assertThat(em.find(Certificate.class, certificate.getId()).getVerificationCode()).isEqualTo("ABCD1234");
    }

    @Test
    void reportViewCountsSeatsAndLeavesOutWithdrawn() {
        enrollment.setStatus(EnrollmentStatus.PASSED);
        enrollment.setFinalGrade(new BigDecimal("90.00"));
        User other = save(user("test-other@example.test", Role.STUDENT));
        save(Enrollment.builder().student(other).cohort(cohort).status(EnrollmentStatus.WITHDRAWN).build());
        em.flush();

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT * FROM cohort_report_view WHERE cohort_id = ?", cohort.getId());
        assertThat(((Number) row.get("ENROLLED_COUNT")).intValue()).isEqualTo(1);
        assertThat(((Number) row.get("PASSED_COUNT")).intValue()).isEqualTo(1);
        assertThat((BigDecimal) row.get("AVERAGE_FINAL_GRADE")).isEqualByComparingTo("90");
    }

    @Test
    void rejectsDuplicateEnrollment() {
        assertRejected(Enrollment.builder().student(student).cohort(cohort).build(),
                "UK_ENROLLMENTS_STUDENT_COHORT");
    }

    @Test
    void rejectsDuplicateLessonOrder() {
        Lesson duplicate = lesson(1);
        duplicate.setCourse(course);
        assertRejected(duplicate, "UK_LESSONS_COURSE_ORDER");
    }

    @Test
    void rejectsCapacityAbove200() {
        assertRejected(cohort(201), "CK_COHORTS_CAPACITY");
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        Cohort invalid = cohort(10);
        invalid.setEndDate(invalid.getStartDate().minusDays(1));
        assertRejected(invalid, "CK_COHORTS_DATES");
    }

    @Test
    void rejectsFixedPenaltyWithoutPercent() {
        assertRejected(assignment(LatePolicy.FIXED_PENALTY, null), "CK_ASSIGNMENTS_PENALTY_REQUIRED");
    }

    @Test
    void rejectsInvalidPhone() {
        User invalid = user("test-phone@example.test", Role.STUDENT);
        invalid.setPhone("01312345678");
        assertRejected(invalid, "CK_USERS_PHONE");
    }

    private void assertRejected(Object entity, String constraint) {
        assertThatThrownBy(() -> {
            em.persist(entity);
            em.flush();
        }).isInstanceOf(PersistenceException.class).hasStackTraceContaining(constraint);
    }

    private <T> T save(T entity) {
        em.persist(entity);
        return entity;
    }

    private User user(String email, Role role) {
        return User.builder().fullName("Schema Test").email(email).password("not-a-real-hash")
                .phone("01012345678").role(role).build();
    }

    private Lesson lesson(int order) {
        return Lesson.builder().title("Lesson " + order).content("text").orderIndex(order)
                .durationMinutes(30).build();
    }

    private Cohort cohort(int capacity) {
        return Cohort.builder().course(course).name("Schema test cohort").capacity(capacity)
                .startDate(LocalDate.of(2027, 2, 1)).endDate(LocalDate.of(2027, 4, 1)).build();
    }

    private Assignment assignment(LatePolicy policy, Integer penalty) {
        return Assignment.builder().cohort(cohort).title("Task").description("d").maxScore(100)
                .dueAt(LocalDateTime.now().plusDays(1)).latePolicy(policy).penaltyPercent(penalty).build();
    }
}
