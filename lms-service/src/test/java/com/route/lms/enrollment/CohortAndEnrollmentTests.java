package com.route.lms.enrollment;

import com.jayway.jsonpath.JsonPath;
import com.route.lms.auth.service.TokenService;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.entity.LessonProgress;
import com.route.lms.enrollment.event.EnrollmentConfirmed;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class CohortAndEnrollmentTests {

    @Autowired MockMvc mvc;
    @Autowired TokenService tokens;
    @Autowired EntityManager em;
    @Autowired ApplicationEventPublisher events;

    private User instructor;
    private User student;
    private String admin;
    private String studentToken;
    private Course course;

    @BeforeEach
    void setUp() {
        instructor = user("Teacher", Role.INSTRUCTOR);
        student = user("Student A", Role.STUDENT);
        admin = token(user("Admin", Role.ADMIN));
        studentToken = token(student);
        course = course("Zz Enroll course", CourseStatus.PUBLISHED, null);
    }

    @Test
    void adminOpensACohort() throws Exception {
        open(admin, course, "2027-02-01", "2027-04-01", 20).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.courseTitle").value("Zz Enroll course"));
        open(token(instructor), course, "2027-02-01", "2027-04-01", 20).andExpect(status().isForbidden());
    }

    @Test
    void cohortNeedsValidDatesCapacityAndAPublishedCourse() throws Exception {
        open(admin, course, "2027-02-01", "2027-02-01", 20).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].message").value("endDate must be after startDate"));
        open(admin, course, "2027-02-01", "2027-04-01", 0).andExpect(status().isBadRequest());
        open(admin, course, "2027-02-01", "2027-04-01", 201).andExpect(status().isBadRequest());
        open(admin, course("Zz Enroll draft", CourseStatus.DRAFT, null), "2027-02-01", "2027-04-01", 5)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COURSE_NOT_PUBLISHED"));
    }

    @Test
    void onlyTheListedStatusChangesAreAllowed() throws Exception {
        for (CohortStatus from : CohortStatus.values()) {
            for (CohortStatus to : CohortStatus.values()) {
                boolean allowed = from == CohortStatus.OPEN && to == CohortStatus.IN_PROGRESS
                        || to == CohortStatus.CANCELLED
                        && (from == CohortStatus.OPEN || from == CohortStatus.IN_PROGRESS);
                Cohort cohort = cohort(course, 5, from);
                call(HttpMethod.PATCH, "/admin/cohorts/" + cohort.getId() + "/status", admin,
                        "{\"status\":\"" + to + "\"}").andExpect(status().is(allowed ? 200 : 409));
            }
        }
    }

    @Test
    void enrollFollowsTheRulesAgainstTheDatabase() throws Exception {
        Cohort cohort = cohort(course, 1, CohortStatus.OPEN);
        enroll(cohort, token(instructor)).andExpect(status().isForbidden());
        enroll(cohort, studentToken).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        rejected(enroll(cohort, studentToken), 409, "ALREADY_ENROLLED");
        rejected(enroll(cohort, token(user("Student B", Role.STUDENT))), 409, "COHORT_FULL");
        rejected(enroll(cohort(course, 1, CohortStatus.IN_PROGRESS), studentToken), 409, "COHORT_NOT_OPEN");
        call(HttpMethod.POST, "/cohorts/999999999/enrollments", studentToken, null).andExpect(status().isNotFound());

        Cohort next = cohort(course("Zz Enroll next", CourseStatus.PUBLISHED, course), 5, CohortStatus.OPEN);
        rejected(enroll(next, studentToken), 422, "PREREQUISITE_NOT_MET");
        em.createQuery("update Enrollment e set e.status = PASSED where e.student = :s")
                .setParameter("s", student).executeUpdate();
        enroll(next, studentToken).andExpect(status().isCreated());
    }

    @Test
    void withdrawFreesTheSeat() throws Exception {
        Cohort cohort = cohort(course, 1, CohortStatus.OPEN);
        int id = JsonPath.read(enroll(cohort, studentToken).andReturn().getResponse().getContentAsString(), "$.id");
        String other = token(user("Student B", Role.STUDENT));
        call(HttpMethod.DELETE, "/enrollments/" + id, other, null).andExpect(status().isForbidden());
        call(HttpMethod.DELETE, "/enrollments/" + id, studentToken, null).andExpect(status().isNoContent());
        rejected(call(HttpMethod.DELETE, "/enrollments/" + id, studentToken, null), 409, "ENROLLMENT_NOT_ACTIVE");
        enroll(cohort, other).andExpect(status().isCreated());
    }

    @Test
    void withdrawIsTooLateWhenTheCohortIsCompleted() throws Exception {
        Enrollment enrollment = enrollment(cohort(course, 1, CohortStatus.COMPLETED), student,
                EnrollmentStatus.ACTIVE);
        rejected(call(HttpMethod.DELETE, "/enrollments/" + enrollment.getId(), studentToken, null), 409,
                "COHORT_COMPLETED");
    }

    @Test
    void myEnrollmentsShowProgressWithoutExtraQueries() throws Exception {
        Enrollment first = enrollment(cohort(course, 5, CohortStatus.IN_PROGRESS), student, EnrollmentStatus.ACTIVE);
        course.getLessons().stream().limit(2).forEach(lesson ->
                em.persist(LessonProgress.builder().enrollment(first).lesson(lesson).build()));
        Course empty = course("Zz Enroll second", CourseStatus.PUBLISHED, null);
        enrollment(cohort(empty, 5, CohortStatus.OPEN), student, EnrollmentStatus.ACTIVE);
        enrollment(cohort(empty, 5, CohortStatus.OPEN), user("Student B", Role.STUDENT), EnrollmentStatus.ACTIVE);
        em.flush();
        em.clear();
        Statistics statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        call(HttpMethod.GET, "/enrollments/me", studentToken, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].progressPercent").value(contains(0, 67)))
                .andExpect(jsonPath("$[1].courseTitle").value("Zz Enroll course"))
                .andExpect(jsonPath("$[1].cohortName").value("Zz cohort"));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
    }

    @Test
    void completingALessonTwiceKeepsOneRecord() throws Exception {
        Enrollment enrollment = enrollment(cohort(course, 5, CohortStatus.IN_PROGRESS), student,
                EnrollmentStatus.ACTIVE);
        Long lesson = course.getLessons().iterator().next().getId();
        String first = complete(enrollment, lesson, studentToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.progressPercent").value(33)).andReturn().getResponse().getContentAsString();
        em.clear();
        int again = JsonPath.read(complete(enrollment, lesson, studentToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.progressPercent").value(33))
                .andReturn().getResponse().getContentAsString(), "$.id");
        assertThat(again).isEqualTo(JsonPath.<Integer>read(first, "$.id"));
    }

    @Test
    void lessonsAreCompletedOnlyByTheActiveStudentInARunningCohort() throws Exception {
        Long lesson = course.getLessons().iterator().next().getId();
        Enrollment active = enrollment(cohort(course, 5, CohortStatus.IN_PROGRESS), student,
                EnrollmentStatus.ACTIVE);
        complete(active, lesson, token(user("Student B", Role.STUDENT))).andExpect(status().isForbidden());
        complete(active, lesson, admin).andExpect(status().isForbidden());
        Long foreign = course("Zz Enroll other", CourseStatus.PUBLISHED, null).getLessons().iterator().next().getId();
        rejected(complete(active, foreign, studentToken), 404, "LESSON_NOT_FOUND");
        rejected(complete(enrollment(cohort(course, 5, CohortStatus.OPEN), student, EnrollmentStatus.ACTIVE),
                lesson, studentToken), 409, "COHORT_NOT_IN_PROGRESS");
        rejected(complete(enrollment(cohort(course, 5, CohortStatus.IN_PROGRESS), student,
                EnrollmentStatus.WITHDRAWN), lesson, studentToken), 409, "ENROLLMENT_NOT_ACTIVE");
    }

    private ResultActions complete(Enrollment enrollment, Long lessonId, String token) throws Exception {
        return call(HttpMethod.POST, "/enrollments/" + enrollment.getId() + "/lessons/" + lessonId + "/complete",
                token, null);
    }

    @Test
    void rosterIsForAdminsAndTheCourseInstructor() throws Exception {
        Cohort cohort = cohort(course, 5, CohortStatus.OPEN);
        enrollment(cohort, user("Student C", Role.STUDENT), EnrollmentStatus.ACTIVE);
        enrollment(cohort, student, EnrollmentStatus.ACTIVE);
        enrollment(cohort, user("Student B", Role.STUDENT), EnrollmentStatus.WITHDRAWN);
        String path = "/admin/cohorts/" + cohort.getId() + "/enrollments";

        call(HttpMethod.GET, path, token(instructor), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].studentName").value(contains("Student A", "Student C")))
                .andExpect(jsonPath("$.totalItems").value(2));
        call(HttpMethod.GET, path + "?size=1&page=1", admin, null)
                .andExpect(jsonPath("$.items[*].studentName").value(contains("Student C")));
        call(HttpMethod.GET, path, token(user("Other teacher", Role.INSTRUCTOR)), null)
                .andExpect(status().isForbidden());
        call(HttpMethod.GET, path, studentToken, null).andExpect(status().isForbidden());
    }

    @Test
    void welcomeIsLoggedOnlyAfterTheCommit(CapturedOutput output) {
        TestTransaction.end();

        TestTransaction.start();
        events.publishEvent(new EnrollmentConfirmed(1L, "Rolled Back", "rolled-back@example.test", "c", "h"));
        TestTransaction.end();
        TestTransaction.start();
        events.publishEvent(new EnrollmentConfirmed(2L, "Committed Student", "committed@example.test", "c", "h"));
        TestTransaction.flagForCommit();
        TestTransaction.end();

        // The listener runs on another thread.
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(output).contains("Welcome Committed Student"));
        assertThat(output).doesNotContain("Welcome Rolled Back");
    }

    private ResultActions open(String token, Course course, String start, String end, int capacity)
            throws Exception {
        return call(HttpMethod.POST, "/admin/cohorts", token,
                "{\"courseId\":%d,\"name\":\"Zz cohort\",\"startDate\":\"%s\",\"endDate\":\"%s\",\"capacity\":%d}"
                        .formatted(course.getId(), start, end, capacity));
    }

    private ResultActions enroll(Cohort cohort, String token) throws Exception {
        return call(HttpMethod.POST, "/cohorts/" + cohort.getId() + "/enrollments", token, null);
    }

    private static void rejected(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    private ResultActions call(HttpMethod method, String path, String token, String json) throws Exception {
        var request = request(method, "/api/v1" + path).header("Authorization", "Bearer " + token);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private <T> T save(T entity) {
        em.persist(entity);
        em.flush();
        return entity;
    }

    private User user(String name, Role role) {
        return save(User.builder().fullName(name).email("enroll-" + name.replace(' ', '-') + "@example.test")
                .password("unused").role(role).build());
    }

    private String token(User user) {
        return tokens.issueAccessToken(user);
    }

    private Course course(String title, CourseStatus status, Course prerequisite) {
        Course course = Course.builder().title(title).description("d").level(CourseLevel.BEGINNER).status(status)
                .instructor(instructor).prerequisite(prerequisite).build();
        for (int order = 1; order <= 3; order++) {
            course.addLesson(Lesson.builder().title("L").content("c").orderIndex(order).durationMinutes(5).build());
        }
        return save(course);
    }

    private Cohort cohort(Course course, int capacity, CohortStatus status) {
        return save(Cohort.builder().course(course).name("Zz cohort").startDate(LocalDate.of(2027, 2, 1))
                .endDate(LocalDate.of(2027, 4, 1)).capacity(capacity).status(status).build());
    }

    private Enrollment enrollment(Cohort cohort, User student, EnrollmentStatus status) {
        return save(Enrollment.builder().cohort(cohort).student(student).status(status).build());
    }
}
