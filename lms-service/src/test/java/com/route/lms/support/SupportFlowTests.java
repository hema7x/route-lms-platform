package com.route.lms.support;

import com.route.lms.ApiTest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SupportFlowTests extends ApiTest {

    @Test
    void aReportGoesToTheInstructorOrTheAdministration() throws Exception {
        User instructor = user("Help teacher", Role.INSTRUCTOR);
        User learner = user("Help student", Role.STUDENT);
        String teacher = token(instructor);
        String student = token(learner);
        String admin = token(user("Help admin", Role.ADMIN));
        Cohort cohort = cohort(course("Help", instructor, CourseStatus.PUBLISHED, 1), CohortStatus.IN_PROGRESS, 9);
        enroll(learner, cohort);
        String json = "{\"cohortId\":%s,\"type\":\"GRADE\",\"subject\":\"My grade\",\"content\":\"%s\"}";
        post("/reports", student, json.formatted(cohort.getId(), "short"), 400);
        post("/reports", token(user("Help out", Role.STUDENT)), json.formatted(cohort.getId(), "Long enough text"),
                403);
        int mine = read(post("/reports", student, json.formatted(cohort.getId(), "Please look at it again"), 201),
                "$.id");
        int site = read(post("/reports", student, json.formatted("null", "The photo does not change"), 201), "$.id");

        assertThat(SupportFlowTests.<List<Integer>>read(get("/reports", teacher), "$[*].id")).containsExactly(mine);
        assertThat(SupportFlowTests.<List<Integer>>read(get("/reports", admin), "$[*].id")).contains(site)
                .doesNotContain(mine);
        call(HttpMethod.GET, "/reports/" + mine, admin, null, 404);
        call(HttpMethod.GET, "/reports/" + site, teacher, null, 404);
        assertThat(SupportFlowTests.<Integer>read(get("/badges", teacher), "$.reports")).isEqualTo(1);

        assertThat(SupportFlowTests.<String>read(post("/reports/" + mine + "/replies", teacher,
                "{\"content\":\"Fixed\"}", 201), "$.status")).isEqualTo("ANSWERED");
        assertThat(SupportFlowTests.<Integer>read(get("/badges", teacher), "$.reports")).isZero();
        assertThat(SupportFlowTests.<String>read(post("/reports/" + mine + "/solve", teacher, null, 200),
                "$.status")).isEqualTo("SOLVED");
        assertThat(SupportFlowTests.<String>read(post("/reports/" + mine + "/replies", student,
                "{\"content\":\"Still wrong\"}", 201), "$.status")).isEqualTo("WAITING");
        assertThat(get("/notifications", student)).contains("replied to the report", "Your report is solved");
        assertThat(get("/notifications", admin)).contains("sent a report");
        int note = read(get("/notifications", student), "$[0].id");
        post("/notifications/" + note + "/read", teacher, null, 404);
        post("/notifications/" + note + "/read", student, null, 204);
        post("/notifications/read-all", student, null, 204);
        assertThat(SupportFlowTests.<Integer>read(get("/badges", student), "$.notifications")).isZero();
    }
}
