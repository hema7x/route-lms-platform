package com.route.lms.certificate;

import com.route.lms.certificate.service.CohortClosingService;
import com.route.lms.certificate.service.VerificationCodeGenerator;
import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.LatePolicy;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Not transactional, because it checks what the service itself rolls back. The data is deleted afterwards. */
@SpringBootTest
class CohortClosingRollbackTests {

    @MockitoBean VerificationCodeGenerator codes;
    @Autowired CohortClosingService closingService;
    @Autowired TransactionTemplate transaction;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    private final List<Object> created = new ArrayList<>();
    private Long cohortId;

    @BeforeEach
    void setUp() {
        transaction.executeWithoutResult(status -> {
            User teacher = save(user("teacher", Role.INSTRUCTOR));
            Course course = save(Course.builder().title("Zz Rollback course").description("d")
                    .level(CourseLevel.BEGINNER).status(CourseStatus.PUBLISHED).instructor(teacher).build());
            Cohort cohort = save(Cohort.builder().course(course).name("Zz").startDate(LocalDate.of(2027, 2, 1))
                    .endDate(LocalDate.of(2027, 4, 1)).capacity(5).status(CohortStatus.IN_PROGRESS).build());
            Assignment assignment = save(Assignment.builder().cohort(cohort).title("T").description("d")
                    .maxScore(100).dueAt(LocalDateTime.now()).latePolicy(LatePolicy.REJECT_LATE).build());
            for (String name : List.of("one", "two")) {
                User student = save(user(name, Role.STUDENT));
                save(Enrollment.builder().cohort(cohort).student(student).build());
                save(Submission.builder().assignment(assignment).student(student).content("c")
                        .finalScore(BigDecimal.valueOf(90)).build());
            }
            cohortId = cohort.getId();
        });
    }

    @AfterEach
    void cleanUp() {
        transaction.executeWithoutResult(status -> {
            for (Object entity : created.reversed()) {
                em.remove(em.merge(entity));
                em.flush();
            }
        });
    }

    @Test
    void aFailureOnTheSecondCertificateSavesNothing() {
        when(codes.generate()).thenReturn("ZZROLL01").thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> closingService.close(cohortId)).hasMessage("boom");

        verify(codes, times(2)).generate();
        assertThat(count("SELECT COUNT(*) FROM certificates WHERE verification_code = ?", "ZZROLL01")).isZero();
        assertThat(count("SELECT COUNT(*) FROM cohorts WHERE id = ? AND status = 'IN_PROGRESS'", cohortId)).isOne();
        assertThat(count("SELECT COUNT(*) FROM enrollments WHERE cohort_id = ? AND status = 'ACTIVE' "
                + "AND final_grade IS NULL", cohortId)).isEqualTo(2);
    }

    private int count(String sql, Object argument) {
        return jdbc.queryForObject(sql, Integer.class, argument);
    }

    private <T> T save(T entity) {
        em.persist(entity);
        created.add(entity);
        return entity;
    }

    private static User user(String name, Role role) {
        return User.builder().fullName("Zz " + name).email("rollback-" + name + "@example.test").password("unused")
                .role(role).build();
    }
}
