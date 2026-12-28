package com.route.lms.certificate;

import com.jayway.jsonpath.JsonPath;
import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.LatePolicy;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.auth.service.TokenService;
import com.route.lms.certificate.entity.Certificate;
import com.route.lms.certificate.event.CertificateIssued;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class CohortClosingTests {

    @Autowired MockMvc mvc;
    @Autowired TokenService tokens;
    @Autowired EntityManager em;
    @Autowired ApplicationEvents events;

    private User teacher;
    private String admin;
    private Cohort cohort;
    private Assignment first;
    private Assignment second;

    @BeforeEach
    void setUp() {
        teacher = user("Teacher", Role.INSTRUCTOR);
        admin = token(user("Admin", Role.ADMIN));
        Course course = save(Course.builder().title("Zz Closing course").description("d")
                .level(CourseLevel.BEGINNER).status(CourseStatus.PUBLISHED).instructor(teacher).build());
        cohort = save(Cohort.builder().course(course).name("Zz cohort").startDate(LocalDate.of(2027, 2, 1))
                .endDate(LocalDate.of(2027, 4, 1)).capacity(50).status(CohortStatus.IN_PROGRESS).build());
        first = assignment();
        second = assignment();
    }

    @Test
    void closingGradesEveryActiveStudent() throws Exception {
        Enrollment top = student("Top", "100", "80");
        Enrollment border = student("Border", "60", "60");
        Enrollment below = student("Below", "60", "59.98");
        Enrollment missing = student("Missing", "90", null);
        Enrollment withdrawn = student("Withdrawn", "100", "100");
        withdrawn.setStatus(EnrollmentStatus.WITHDRAWN);

        close(admin).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.passed").value(2)).andExpect(jsonPath("$.failed").value(2));
        em.flush();
        em.clear();

        assertResult(top, EnrollmentStatus.PASSED, "90.00");
        assertResult(border, EnrollmentStatus.PASSED, "60.00");
        assertResult(below, EnrollmentStatus.FAILED, "59.99");
        assertResult(missing, EnrollmentStatus.FAILED, "45.00");
        assertResult(withdrawn, EnrollmentStatus.WITHDRAWN, null);
        List<Certificate> certificates = certificates();
        assertThat(certificates).extracting(c -> c.getEnrollment().getId())
                .containsExactlyInAnyOrder(top.getId(), border.getId());
        assertThat(certificates).extracting(Certificate::getVerificationCode).doesNotHaveDuplicates()
                .allMatch(code -> code.matches("[A-Z0-9]{8}"));
        assertThat(events.stream(CertificateIssued.class)).hasSize(2);

        close(admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COHORT_NOT_IN_PROGRESS"));
    }

    @Test
    void onlyAdminsClose() throws Exception {
        close(token(teacher)).andExpect(status().isForbidden());
        call(HttpMethod.POST, "/admin/cohorts/999999999/close", admin).andExpect(status().isNotFound());
    }

    @Test
    void anyoneVerifiesACertificate() throws Exception {
        student("Winner", "90", "91");
        close(admin);
        em.flush();
        em.clear();
        String code = certificates().getFirst().getVerificationCode();
        String body = mvc.perform(request(HttpMethod.GET, "/api/v1/certificates/verify/" + code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("Winner"))
                .andExpect(jsonPath("$.courseTitle").value("Zz Closing course"))
                .andExpect(jsonPath("$.finalGrade").value(90.5))
                .andExpect(jsonPath("$.issuedAt").exists()).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<java.util.Map<String, Object>>read(body, "$")).hasSize(4);
        mvc.perform(request(HttpMethod.GET, "/api/v1/certificates/verify/NOTACODE"))
                .andExpect(status().isNotFound());
    }

    @Test
    void leaderboardShowsTheTopTenByGradeThenName() throws Exception {
        Enrollment member = student("Zed", "95", "95");
        student("Adam", "95", "95");
        student("Best", "99", "99");
        IntStream.rangeClosed(1, 9).forEach(i -> student("Student " + i, "7" + i, "7" + i));
        String path = "/cohorts/" + cohort.getId() + "/leaderboard";
        String memberToken = token(member.getStudent());
        call(HttpMethod.GET, path, memberToken).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        close(admin);

        call(HttpMethod.GET, path, memberToken).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].studentName").value(contains("Best", "Adam", "Zed", "Student 9",
                        "Student 8", "Student 7", "Student 6", "Student 5", "Student 4", "Student 3")))
                .andExpect(jsonPath("$[0].rank").value(1));
        call(HttpMethod.GET, path, token(teacher)).andExpect(status().isOk());
        call(HttpMethod.GET, path, token(user("Stranger", Role.STUDENT))).andExpect(status().isForbidden());
        call(HttpMethod.GET, path, token(user("Teacher 2", Role.INSTRUCTOR))).andExpect(status().isForbidden());
    }

    @Test
    void reportKeepsCohortsWithEnoughEnrollments() throws Exception {
        student("One", "90", "90");
        student("Two", "40", "40");
        student("Gone", null, null).setStatus(EnrollmentStatus.WITHDRAWN);
        close(admin);
        em.flush();
        String mine = "$[?(@.cohortId == " + cohort.getId() + ")]";
        report("2", admin).andExpect(status().isOk())
                .andExpect(jsonPath(mine + ".courseTitle").value("Zz Closing course"))
                .andExpect(jsonPath(mine + ".enrolledCount").value(2))
                .andExpect(jsonPath(mine + ".passedCount").value(1))
                .andExpect(jsonPath(mine + ".averageFinalGrade").value(65));
        report("3", admin).andExpect(jsonPath(mine, hasSize(0)));
        report("-1", admin).andExpect(status().isBadRequest());
        report("0 OR 1=1", admin).andExpect(status().isBadRequest());
        report("0", token(teacher)).andExpect(status().isForbidden());
    }

    private ResultActions report(String min, String token) throws Exception {
        return mvc.perform(request(HttpMethod.GET, "/api/v1/admin/reports/cohorts").param("minEnrollments", min)
                .header("Authorization", "Bearer " + token));
    }

    private ResultActions close(String token) throws Exception {
        em.flush();
        return call(HttpMethod.POST, "/admin/cohorts/" + cohort.getId() + "/close", token);
    }

    private ResultActions call(HttpMethod method, String path, String token) throws Exception {
        return mvc.perform(request(method, "/api/v1" + path).header("Authorization", "Bearer " + token));
    }

    private void assertResult(Enrollment enrollment, EnrollmentStatus status, String grade) {
        Enrollment saved = em.find(Enrollment.class, enrollment.getId());
        assertThat(saved.getStatus()).isEqualTo(status);
        // Oracle returns 90.00 as 90, so compare the value and not the number of decimals.
        assertThat(saved.getFinalGrade()).usingComparator(Comparator.nullsFirst(Comparator.naturalOrder()))
                .isEqualTo(grade == null ? null : new BigDecimal(grade));
    }

    private List<Certificate> certificates() {
        return em.createQuery("from Certificate c where c.enrollment.cohort.id = :id", Certificate.class)
                .setParameter("id", cohort.getId()).getResultList();
    }

    private Enrollment student(String name, String firstScore, String secondScore) {
        User student = user(name, Role.STUDENT);
        submission(first, student, firstScore);
        submission(second, student, secondScore);
        return save(Enrollment.builder().cohort(cohort).student(student).build());
    }

    private void submission(Assignment assignment, User student, String score) {
        if (score != null) {
            save(Submission.builder().assignment(assignment).student(student).content("c")
                    .score(new BigDecimal(score)).finalScore(new BigDecimal(score)).build());
        }
    }

    private Assignment assignment() {
        return save(Assignment.builder().cohort(cohort).title("Task").description("d").maxScore(100)
                .dueAt(LocalDateTime.now()).latePolicy(LatePolicy.REJECT_LATE).build());
    }

    private String token(User user) {
        return tokens.issueAccessToken(user);
    }

    private User user(String name, Role role) {
        return save(User.builder().fullName(name).email("closing-" + name.replace(' ', '-') + "@example.test")
                .password("unused").role(role).build());
    }

    private <T> T save(T entity) {
        em.persist(entity);
        em.flush();
        return entity;
    }
}
