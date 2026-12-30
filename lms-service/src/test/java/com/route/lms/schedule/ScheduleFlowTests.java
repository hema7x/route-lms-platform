package com.route.lms.schedule;

import com.route.lms.ApiTest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleFlowTests extends ApiTest {

    @Test
    void announcementsAndLiveClassesReachTheGroup() throws Exception {
        User instructor = user("Plan teacher", Role.INSTRUCTOR);
        User student = user("Plan student", Role.STUDENT);
        String teacher = token(instructor);
        Cohort cohort = cohort(course("Plan", instructor, CourseStatus.PUBLISHED, 1), CohortStatus.OPEN, 9);
        enroll(student, cohort);
        String path = "/cohorts/" + cohort.getId();
        post(path + "/announcements", token(student), "{\"content\":\"x\"}", 403);
        post(path + "/announcements", teacher, "{\"content\":\"Read lesson 1\"}", 201);
        assertThat(get("/announcements", token(student))).contains("Read lesson 1");
        assertThat(get(path + "/announcements", token(student))).contains("Read lesson 1");

        String live = "{\"title\":\"Review\",\"startsAt\":\"%s\",\"url\":\"%s\"}";
        String soon = LocalDateTime.now().plusDays(2).withNano(0).toString();
        post(path + "/live-classes", teacher, live.formatted("2020-01-01T10:00:00", "https://meet.test/a"), 400);
        post(path + "/live-classes", teacher, live.formatted(soon, "javascript:alert(1)"), 400);
        int id = read(post(path + "/live-classes", teacher, live.formatted(soon, "https://meet.test/a"), 201), "$.id");
        assertThat(ScheduleFlowTests.<List<String>>read(get("/schedule", token(student)), "$[*].kind"))
                .containsExactly("GROUP", "LIVE", "GROUP");
        call(HttpMethod.DELETE, "/live-classes/" + id, token(user("Plan other", Role.INSTRUCTOR)), null, 403);
        call(HttpMethod.DELETE, "/live-classes/" + id, teacher, null, 204);
        assertThat(get("/notifications", token(student)))
                .contains("New announcement", "Live class in", "Live class cancelled");
    }
}
