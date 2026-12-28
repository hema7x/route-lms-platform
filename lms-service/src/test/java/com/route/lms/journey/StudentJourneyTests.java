package com.route.lms.journey;

import com.jayway.jsonpath.JsonPath;
import com.route.lms.assistant.client.AssistantClient;
import com.route.lms.auth.service.TokenService;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** The whole life of a student, through the API only. The one mock is the call to assistant-service. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StudentJourneyTests {

    private static final String PASSWORD = "Journey-2027!";

    @MockitoBean AssistantClient assistant;
    @Autowired MockMvc mvc;
    @Autowired TokenService tokens;
    @Autowired EntityManager em;

    @Test
    void fromRegistrationToAVerifiedCertificate() throws Exception {
        // An admin cannot be created through the API, so this one is inserted directly.
        User adminUser = User.builder().fullName("Zz Admin").email("journey-admin@example.test")
                .password("unused").role(Role.ADMIN).build();
        em.persist(adminUser);
        String admin = tokens.issueAccessToken(adminUser);

        // The course and its cohort
        call(HttpMethod.POST, "/admin/users", admin, account("Zz Teacher", "journey-teacher@example.test"), 201);
        String teacher = login("journey-teacher@example.test");
        String course = call(HttpMethod.POST, "/courses", teacher, """
                {"title":"Zz Journey course","description":"d","level":"BEGINNER","tags":["zz-journey"]}""", 201);
        int courseId = read(course, "$.id");
        int firstLesson = lesson(teacher, courseId, 1);
        int secondLesson = lesson(teacher, courseId, 2);
        call(HttpMethod.PATCH, "/courses/" + courseId + "/publish", teacher, null, 200);
        LocalDate start = LocalDate.now().plusDays(7);
        int cohortId = read(call(HttpMethod.POST, "/admin/cohorts", admin, """
                {"courseId":%d,"name":"Zz cohort","startDate":"%s","endDate":"%s","capacity":1}"""
                .formatted(courseId, start, start.plusMonths(1)), 201), "$.id");

        // Register and enroll
        call(HttpMethod.POST, "/auth/register", null, account("Zz Student", "journey-student@example.test"), 201);
        String student = login("journey-student@example.test");
        int enrollmentId = read(call(HttpMethod.POST, "/cohorts/" + cohortId + "/enrollments", student, null, 201),
                "$.id");
        call(HttpMethod.PATCH, "/admin/cohorts/" + cohortId + "/status", admin, "{\"status\":\"IN_PROGRESS\"}", 200);

        // Complete the lessons, with a question to the assistant on the way
        when(assistant.answerQuestion("Lesson 1", "Content 1", "Why?")).thenReturn("Because.");
        String answer = call(HttpMethod.POST, "/lessons/" + firstLesson + "/ask", student, "{\"question\":\"Why?\"}", 200);
        assertThat(JsonPath.<String>read(answer, "$.answer")).isEqualTo("Because.");
        assertThat(complete(student, enrollmentId, firstLesson)).isEqualTo(50);
        assertThat(complete(student, enrollmentId, secondLesson)).isEqualTo(100);

        // Submit, get an AI draft, and grade
        int assignmentId = read(call(HttpMethod.POST, "/cohorts/" + cohortId + "/assignments", teacher, """
                {"title":"Task","description":"Write it","maxScore":40,"dueAt":"%s","latePolicy":"REJECT_LATE"}"""
                .formatted(LocalDateTime.now().plusDays(1).withNano(0)), 201), "$.id");
        int submissionId = read(call(HttpMethod.POST, "/assignments/" + assignmentId + "/submissions", student,
                "{\"content\":\"My answer\"}", 201), "$.id");
        when(assistant.draftFeedback("Write it", 40, "My answer")).thenReturn("Good start.");
        String drafts = call(HttpMethod.POST, "/assignments/" + assignmentId + "/ai-feedback", teacher, null, 200);
        assertThat(JsonPath.<Integer>read(drafts, "$.succeeded")).isEqualTo(1);
        String submission = call(HttpMethod.GET, "/submissions/" + submissionId, teacher, null, 200);
        assertThat(JsonPath.<String>read(submission, "$.aiFeedbackDraft")).isEqualTo("Good start.");
        call(HttpMethod.PUT, "/submissions/" + submissionId + "/grade", teacher,
                "{\"score\":35,\"feedback\":\"Well done\"}", 200);

        // Close the cohort and check the certificate without logging in
        String closed = call(HttpMethod.POST, "/admin/cohorts/" + cohortId + "/close", admin, null, 200);
        assertThat(JsonPath.<Integer>read(closed, "$.passed")).isEqualTo(1);
        String mine = call(HttpMethod.GET, "/enrollments/me", student, null, 200);
        assertThat(mine).contains("\"PASSED\"");
        // The code is not in any response, so it is read from the database.
        String code = em.createQuery("select c.verificationCode from Certificate c where c.enrollment.id = :id",
                String.class).setParameter("id", (long) enrollmentId).getSingleResult();
        String certificate = call(HttpMethod.GET, "/certificates/verify/" + code, null, null, 200);
        assertThat(JsonPath.<String>read(certificate, "$.studentName")).isEqualTo("Zz Student");
        assertThat(JsonPath.<String>read(certificate, "$.courseTitle")).isEqualTo("Zz Journey course");
        assertThat(JsonPath.<Number>read(certificate, "$.finalGrade").doubleValue()).isEqualTo(87.5);
    }

    private int lesson(String teacher, int courseId, int order) throws Exception {
        return read(call(HttpMethod.POST, "/courses/" + courseId + "/lessons", teacher, """
                {"title":"Lesson %1$d","content":"Content %1$d","orderIndex":%1$d,"durationMinutes":10}"""
                .formatted(order), 201), "$.id");
    }

    private int complete(String student, int enrollmentId, int lessonId) throws Exception {
        return read(call(HttpMethod.POST, "/enrollments/" + enrollmentId + "/lessons/" + lessonId + "/complete",
                student, null, 200), "$.progressPercent");
    }

    private String login(String email) throws Exception {
        return JsonPath.read(call(HttpMethod.POST, "/auth/login", null,
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD), 200), "$.accessToken");
    }

    private static String account(String name, String email) {
        return "{\"fullName\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"phone\":\"01012345678\"}"
                .formatted(name, email, PASSWORD);
    }

    private static int read(String json, String path) {
        return JsonPath.<Integer>read(json, path);
    }

    /** Clears the persistence context after each call, so the next one reads the database like a new request. */
    private String call(HttpMethod method, String path, String token, String json, int expectedStatus)
            throws Exception {
        var request = request(method, "/api/v1" + path);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        var response = mvc.perform(request).andReturn().getResponse();
        String body = response.getContentAsString();
        assertThat(response.getStatus()).as("%s %s: %s", method, path, body).isEqualTo(expectedStatus);
        em.flush();
        em.clear();
        return body;
    }
}
