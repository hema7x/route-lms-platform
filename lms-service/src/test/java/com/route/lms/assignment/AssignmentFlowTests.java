package com.route.lms.assignment;

import com.jayway.jsonpath.JsonPath;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.auth.service.TokenService;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AssignmentFlowTests {

    private static final LocalDateTime TOMORROW = LocalDateTime.now().plusDays(1);
    private static final LocalDateTime YESTERDAY = LocalDateTime.now().minusDays(1);

    @Autowired MockMvc mvc;
    @Autowired TokenService tokens;
    @Autowired EntityManager em;

    private Cohort cohort;
    private Enrollment enrollment;
    private String instructor;
    private String otherInstructor;
    private String admin;
    private String student;
    private String otherStudent;

    @BeforeEach
    void setUp() {
        User teacher = user("teacher", Role.INSTRUCTOR);
        User learner = user("learner", Role.STUDENT);
        instructor = tokens.issueAccessToken(teacher);
        student = tokens.issueAccessToken(learner);
        otherInstructor = tokens.issueAccessToken(user("teacher2", Role.INSTRUCTOR));
        otherStudent = tokens.issueAccessToken(user("learner2", Role.STUDENT));
        admin = tokens.issueAccessToken(user("admin", Role.ADMIN));
        Course course = save(Course.builder().title("Zz Assignment course").description("d")
                .level(CourseLevel.BEGINNER).status(CourseStatus.PUBLISHED).instructor(teacher).build());
        cohort = save(Cohort.builder().course(course).name("Zz cohort").startDate(LocalDate.of(2027, 2, 1))
                .endDate(LocalDate.of(2027, 4, 1)).capacity(5).status(CohortStatus.IN_PROGRESS).build());
        enrollment = save(Enrollment.builder().cohort(cohort).student(learner).build());
    }

    @Test
    void onlyTheCourseInstructorCreatesAssignments() throws Exception {
        create(instructor, TOMORROW, "REJECT_LATE", 10).andExpect(status().isCreated())
                .andExpect(jsonPath("$.penaltyPercent").value(nullValue()));
        create(otherInstructor, TOMORROW, "REJECT_LATE", null).andExpect(status().isForbidden());
        create(admin, TOMORROW, "REJECT_LATE", null).andExpect(status().isForbidden());
        create(student, TOMORROW, "REJECT_LATE", null).andExpect(status().isForbidden());
    }

    @Test
    void fixedPenaltyNeedsAPercentUpTo50() throws Exception {
        create(instructor, TOMORROW, "FIXED_PENALTY", null).andExpect(status().isBadRequest());
        create(instructor, TOMORROW, "FIXED_PENALTY", 51).andExpect(status().isBadRequest());
        create(instructor, TOMORROW, "FIXED_PENALTY", 50).andExpect(status().isCreated());
    }

    @Test
    void studentSubmitsOnce() throws Exception {
        int id = assignment(TOMORROW, "REJECT_LATE", null);
        submit(id, student).andExpect(status().isCreated()).andExpect(jsonPath("$.late").value(false))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        rejected(submit(id, student), 409, "ALREADY_SUBMITTED");
        rejected(submit(id, otherStudent), 403, "NOT_ENROLLED");
        submit(id, instructor).andExpect(status().isForbidden());
        rejected(submit(999999999, student), 404, "ASSIGNMENT_NOT_FOUND");
        call(HttpMethod.POST, "/assignments/" + id + "/submissions", student, "{\"content\":\" \"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void withdrawnStudentCannotSubmit() throws Exception {
        enrollment.setStatus(EnrollmentStatus.WITHDRAWN);
        em.flush();
        rejected(submit(assignment(TOMORROW, "REJECT_LATE", null), student), 403, "NOT_ENROLLED");
    }

    @Test
    void rejectLateRefusesLateWork() throws Exception {
        rejected(submit(assignment(YESTERDAY, "REJECT_LATE", null), student), 422, "DEADLINE_PASSED");
    }

    @Test
    void fixedPenaltyReducesOnlyLateWork() throws Exception {
        int late = idOf(submit(assignment(YESTERDAY, "FIXED_PENALTY", 15), student)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.late").value(true)));
        grade(late, instructor, "80.55").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.score").value(80.55))
                .andExpect(jsonPath("$.finalScore").value(68.47));
        int onTime = idOf(submit(assignment(TOMORROW, "FIXED_PENALTY", 15), student));
        grade(onTime, instructor, "80.55").andExpect(jsonPath("$.finalScore").value(80.55));
    }

    @Test
    void gradeIsLimitedToTheInstructorAndTheMaximum() throws Exception {
        int id = idOf(submit(assignment(TOMORROW, "REJECT_LATE", null), student));
        grade(id, otherInstructor, "50").andExpect(status().isNotFound());
        grade(id, admin, "50").andExpect(status().isForbidden());
        grade(id, student, "50").andExpect(status().isForbidden());
        rejected(grade(id, instructor, "100.01"), 400, "SCORE_TOO_HIGH");
        grade(id, instructor, "-1").andExpect(status().isBadRequest());
        grade(id, instructor, "0").andExpect(status().isOk());
        grade(id, instructor, "100").andExpect(status().isOk());

        cohort.setStatus(CohortStatus.COMPLETED);
        em.flush();
        rejected(grade(id, instructor, "90"), 409, "COHORT_ENDED");
    }

    @Test
    void othersCannotLearnThatASubmissionExists() throws Exception {
        int id = idOf(submit(assignment(TOMORROW, "REJECT_LATE", null), student));
        em.find(Submission.class, (long) id).setAiFeedbackDraft("draft");
        em.flush();
        view(id, student).andExpect(status().isOk()).andExpect(jsonPath("$.aiFeedbackDraft").value(nullValue()));
        view(id, instructor).andExpect(status().isOk()).andExpect(jsonPath("$.aiFeedbackDraft").value("draft"));
        view(id, admin).andExpect(status().isOk());
        rejected(view(id, otherStudent), 404, "SUBMISSION_NOT_FOUND");
        rejected(view(id, otherInstructor), 404, "SUBMISSION_NOT_FOUND");
        rejected(view(999999999, student), 404, "SUBMISSION_NOT_FOUND");
    }

    private ResultActions create(String token, LocalDateTime dueAt, String policy, Integer penalty) throws Exception {
        return call(HttpMethod.POST, "/cohorts/" + cohort.getId() + "/assignments", token, """
                {"title":"Task","description":"d","maxScore":100,"dueAt":"%s","latePolicy":"%s","penaltyPercent":%s}"""
                .formatted(dueAt, policy, penalty));
    }

    private int assignment(LocalDateTime dueAt, String policy, Integer penalty) throws Exception {
        return idOf(create(instructor, dueAt, policy, penalty).andExpect(status().isCreated()));
    }

    private static int idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions submit(int assignmentId, String token) throws Exception {
        return call(HttpMethod.POST, "/assignments/" + assignmentId + "/submissions", token,
                "{\"content\":\"my answer\"}");
    }

    private ResultActions grade(int id, String token, String score) throws Exception {
        return call(HttpMethod.PUT, "/submissions/" + id + "/grade", token,
                "{\"score\":%s,\"feedback\":\"Good\"}".formatted(score));
    }

    private ResultActions view(int id, String token) throws Exception {
        return call(HttpMethod.GET, "/submissions/" + id, token, null);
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
        return save(User.builder().fullName("Zz " + name).email("assign-" + name + "@example.test")
                .password("unused").role(role).build());
    }
}
