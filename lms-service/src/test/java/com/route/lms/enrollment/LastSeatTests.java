package com.route.lms.enrollment;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.enrollment.service.EnrollmentService;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** Not transactional, because each enrollment needs its own real transaction. The data is deleted afterwards. */
@SpringBootTest
class LastSeatTests {

    private static final int STUDENTS = 10;

    @Autowired EnrollmentService enrollmentService;
    @Autowired TransactionTemplate transaction;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    private final List<Long> studentIds = new ArrayList<>();
    private Long teacherId;
    private Long courseId;
    private Long cohortId;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM enrollments WHERE cohort_id = ?", cohortId);
        jdbc.update("DELETE FROM cohorts WHERE id = ?", cohortId);
        jdbc.update("DELETE FROM courses WHERE id = ?", courseId);
        studentIds.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
        jdbc.update("DELETE FROM users WHERE id = ?", teacherId);
    }

    @Test
    void tenStudentsRaceForTheLastSeatAndOneWins() throws Exception {
        createCohort(1);

        List<String> results = enrollAllAtOnce();

        assertThat(results).filteredOn("ENROLLED"::equals).hasSize(1);
        assertThat(results).filteredOn("COHORT_FULL"::equals).hasSize(STUDENTS - 1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM enrollments WHERE cohort_id = ?", Integer.class, cohortId))
                .isEqualTo(1);
    }

    @Test
    void withMoreSeatsTheCohortIsNeverOverfilled() throws Exception {
        createCohort(4);

        List<String> results = enrollAllAtOnce();

        assertThat(results).allMatch(result -> List.of("ENROLLED", "COHORT_FULL", "CONCURRENT_CHANGE").contains(result));
        long enrolled = results.stream().filter("ENROLLED"::equals).count();
        assertThat(enrolled).isBetween(1L, 4L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM enrollments WHERE cohort_id = ?", Long.class, cohortId))
                .isEqualTo(enrolled);
    }

    private List<String> enrollAllAtOnce() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(STUDENTS)) {
            for (Long studentId : studentIds) {
                futures.add(executor.submit(() -> {
                    start.await();
                    try {
                        enrollmentService.enroll(cohortId, studentId);
                        return "ENROLLED";
                    } catch (ApiException e) {
                        return e.getCode();
                    } catch (OptimisticLockingFailureException e) {
                        // Lost twice. The API answers 409 CONCURRENT_CHANGE.
                        return "CONCURRENT_CHANGE";
                    }
                }));
            }
            start.countDown();
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private void createCohort(int capacity) {
        transaction.executeWithoutResult(status -> {
            User teacher = user("teacher", Role.INSTRUCTOR);
            teacherId = teacher.getId();
            for (int i = 0; i < STUDENTS; i++) {
                studentIds.add(user("student" + i, Role.STUDENT).getId());
            }
            Course course = Course.builder().title("Zz Last seat course").description("d")
                    .level(CourseLevel.BEGINNER).status(CourseStatus.PUBLISHED).instructor(teacher).build();
            em.persist(course);
            courseId = course.getId();
            Cohort cohort = Cohort.builder().course(course).name("Zz").startDate(LocalDate.of(2027, 2, 1))
                    .endDate(LocalDate.of(2027, 4, 1)).capacity(capacity).build();
            em.persist(cohort);
            cohortId = cohort.getId();
        });
    }

    private User user(String name, Role role) {
        User user = User.builder().fullName("Zz " + name).email("last-seat-" + name + "@example.test")
                .password("unused").role(role).build();
        em.persist(user);
        return user;
    }
}
