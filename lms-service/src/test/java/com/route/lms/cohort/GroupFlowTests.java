package com.route.lms.cohort;

import com.route.lms.ApiTest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GroupFlowTests extends ApiTest {

    private User instructor;
    private Course course;
    private String teacher;
    private String other;

    @BeforeEach
    void setUp() {
        instructor = user("Group teacher", Role.INSTRUCTOR);
        teacher = token(instructor);
        other = token(user("Group other", Role.INSTRUCTOR));
        course = course("Groups", instructor, CourseStatus.PUBLISHED, 2);
    }

    @Test
    void anInstructorRunsAGroupFromStartToGrades() throws Exception {
        String json = ("{\"courseId\":%d,\"name\":\"Evening\",\"startDate\":\"%s\",\"endDate\":\"%s\","
                + "\"capacity\":1,\"meets\":\"Sat\"}").formatted(course.getId(), LocalDate.now(),
                LocalDate.now().plusDays(9));
        post("/cohorts", other, json, 403);
        int id = read(post("/cohorts", teacher, json, 201), "$.id");
        User student = user("Group student", Role.STUDENT);
        user("Group second", Role.STUDENT);
        post("/cohorts/" + id + "/students", other, email("group-student"), 403);
        post("/cohorts/" + id + "/students", teacher, email("nobody"), 404);
        post("/cohorts/" + id + "/students", teacher, email("group-teacher"), 404);
        int enrollment = read(post("/cohorts/" + id + "/students", teacher, email("group-student"), 201),
                "$.enrollmentId");
        assertThat(post("/cohorts/" + id + "/students", teacher, email("group-student"), 409))
                .contains("ALREADY_ENROLLED");
        assertThat(post("/cohorts/" + id + "/students", teacher, email("group-second"), 409)).contains("COHORT_FULL");

        post("/enrollments/" + enrollment + "/remove", other, null, 403);
        post("/enrollments/" + enrollment + "/remove", teacher, null, 204);
        call(HttpMethod.GET, "/cohorts/" + id, token(student), null, 403);
        post("/cohorts/" + id + "/students", teacher, email("group-student"), 201);
        String group = get("/cohorts/" + id, token(student));
        assertThat(GroupFlowTests.<String>read(group, "$.meets")).isEqualTo("Sat");
        assertThat(GroupFlowTests.<List<?>>read(group, "$.people")).hasSize(1);

        call(HttpMethod.PATCH, "/cohorts/" + id + "/status", other, "{\"status\":\"IN_PROGRESS\"}", 403);
        call(HttpMethod.PATCH, "/cohorts/" + id + "/status", teacher, "{\"status\":\"IN_PROGRESS\"}", 200);
        post("/cohorts/" + id + "/close", other, null, 403);
        assertThat(GroupFlowTests.<Integer>read(post("/cohorts/" + id + "/close", teacher, null, 200), "$.failed"))
                .isEqualTo(1);
        assertThat(get("/notifications", token(student))).contains("has started", "Your final grade is 0.00");
    }

    @Test
    void theStudentsPageCoversOnlyMyCourses() throws Exception {
        User student = user("Seen", Role.STUDENT);
        User hidden = user("Hidden", Role.STUDENT);
        Cohort mine = cohort(course, CohortStatus.IN_PROGRESS, 5);
        Course foreign = course("Foreign", em.merge(user("Third", Role.INSTRUCTOR)), CourseStatus.PUBLISHED, 1);
        enroll(hidden, cohort(foreign, CohortStatus.IN_PROGRESS, 5));
        Enrollment enrollment = enroll(student, mine);
        post("/enrollments/" + enrollment.getId() + "/lessons/" + lessonId(course, 1) + "/complete", token(student),
                null, 200);
        String all = get("/students", teacher);
        assertThat(GroupFlowTests.<List<Integer>>read(all, "$[*].progressPercent")).containsExactly(50);
        assertThat(all).contains("Zz Seen").doesNotContain("Zz Hidden");
        get("/students/" + student.getId(), teacher);
        call(HttpMethod.GET, "/students/" + hidden.getId(), teacher, null, 404);
        assertThat(GroupFlowTests.<List<?>>read(get("/cohorts", teacher), "$")).hasSize(1);
        assertThat(GroupFlowTests.<List<?>>read(get("/cohorts", token(student)), "$")).hasSize(1);
    }

    private static String email(String name) {
        return "{\"email\":\"" + name + "@api.test\"}";
    }
}
