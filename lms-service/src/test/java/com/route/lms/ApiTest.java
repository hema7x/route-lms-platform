package com.route.lms;

import com.jayway.jsonpath.JsonPath;
import com.route.lms.auth.service.TokenService;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@AutoConfigureMockMvc
@Transactional
public abstract class ApiTest {

    protected static final String PASSWORD = "Tests-2027!";

    @Autowired protected MockMvc mvc;
    @Autowired protected TokenService tokens;
    @Autowired protected EntityManager em;
    @Autowired protected PasswordEncoder encoder;

    protected User user(String name, Role role) {
        return save(User.builder().fullName("Zz " + name).email(name.toLowerCase().replace(' ', '-') + "@api.test")
                .password(encoder.encode(PASSWORD)).role(role).build());
    }

    protected String token(User user) {
        return tokens.issueAccessToken(user);
    }

    protected Course course(String title, User instructor, CourseStatus status, int lessons) {
        Course course = Course.builder().title("Zz " + title).description("d").level(CourseLevel.BEGINNER)
                .status(status).instructor(instructor).build();
        IntStream.rangeClosed(1, lessons).forEach(i -> course.addLesson(Lesson.builder().title("Lesson " + i)
                .content("Content " + i).orderIndex(i).durationMinutes(10).build()));
        return save(course);
    }

    protected Cohort cohort(Course course, CohortStatus status, int capacity) {
        return save(Cohort.builder().course(course).name("Zz group").startDate(LocalDate.now())
                .endDate(LocalDate.now().plusDays(30)).capacity(capacity).status(status).build());
    }

    protected Enrollment enroll(User student, Cohort cohort) {
        return save(Enrollment.builder().student(student).cohort(cohort).build());
    }

    protected <T> T save(T entity) {
        em.persist(entity);
        em.flush();
        return entity;
    }

    protected Long lessonId(Course course, int order) {
        return em.createQuery("select l.id from Lesson l where l.course.id = :id and l.orderIndex = :order", Long.class)
                .setParameter("id", course.getId()).setParameter("order", order).getSingleResult();
    }

    protected String get(String path, String token) throws Exception {
        return call(HttpMethod.GET, path, token, null, 200);
    }

    protected String post(String path, String token, String json, int status) throws Exception {
        return call(HttpMethod.POST, path, token, json, status);
    }

    protected String call(HttpMethod method, String path, String token, String json, int status) throws Exception {
        em.flush();
        em.clear();
        var request = request(method, URI.create((path.startsWith("/api") ? "" : "/api/v1") + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        var response = mvc.perform(request).andReturn().getResponse();
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).as("%s %s: %s", method, path, body).isEqualTo(status);
        em.flush();
        em.clear();
        return body;
    }

    protected int upload(String name, String type, byte[] content, String token) throws Exception {
        String body = mvc.perform(multipart("/api/v1/files").file(new MockMultipartFile("file", name, type, content))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return read(body, "$.id");
    }

    protected static <T> T read(String json, String path) {
        return JsonPath.read(json, path);
    }
}
