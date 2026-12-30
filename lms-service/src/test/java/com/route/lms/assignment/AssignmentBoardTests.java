package com.route.lms.assignment;

import com.route.lms.ApiTest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.notification.service.DeadlineReminder;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AssignmentBoardTests extends ApiTest {

    @Test
    void showsAverageMedianHighestAndLowest() throws Exception {
        User instructor = user("Board teacher", Role.INSTRUCTOR);
        String teacher = token(instructor);
        Cohort cohort = cohort(course("Board", instructor, CourseStatus.PUBLISHED, 1), CohortStatus.IN_PROGRESS, 9);
        int brief = upload("brief.pdf", "application/pdf", new byte[]{1}, teacher);
        int id = read(post("/cohorts/" + cohort.getId() + "/assignments", teacher, """
                {"title":"Task","description":"d","maxScore":100,"dueAt":"%s","latePolicy":"REJECT_LATE","fileId":%d}"""
                .formatted(LocalDateTime.now().plusDays(1).withNano(0), brief), 201), "$.id");
        String[] grades = {"50", "90", "70", "61"};
        for (int i = 0; i < grades.length; i++) {
            User student = user("Board " + i, Role.STUDENT);
            enroll(student, em.find(Cohort.class, cohort.getId()));
            int file = upload("a.txt", "text/plain", new byte[]{1}, token(student));
            post("/assignments/" + id + "/submissions", token(student), "{}", 400);
            int submission = read(post("/assignments/" + id + "/submissions", token(student),
                    "{\"fileId\":" + file + "}", 201), "$.id");
            if (i < 3) {
                call(HttpMethod.PUT, "/submissions/" + submission + "/grade", teacher,
                        "{\"score\":" + grades[i] + ",\"feedback\":\"ok\"}", 200);
            }
        }
        User late = user("Board missing", Role.STUDENT);
        enroll(late, em.find(Cohort.class, cohort.getId()));

        String page = get("/assignments/" + id, teacher);
        assertThat(number(page, "$.stats.average")).isEqualTo(70);
        assertThat(number(page, "$.stats.median")).isEqualTo(70);
        assertThat(number(page, "$.stats.highest")).isEqualTo(90);
        assertThat(AssignmentBoardTests.<String>read(page, "$.stats.highestName")).isEqualTo("Zz Board 1");
        assertThat(number(page, "$.stats.lowest")).isEqualTo(50);
        assertThat(number(page, "$.stats.waiting")).isEqualTo(1);
        assertThat(number(page, "$.stats.members")).isEqualTo(5);
        assertThat(AssignmentBoardTests.<List<String>>read(page, "$.missing")).containsExactly("Zz Board missing");
        assertThat(AssignmentBoardTests.<List<?>>read(get("/teaching/assignments", teacher), "$")).hasSize(1);
        assertThat(number(get("/badges", teacher), "$.assignments")).isEqualTo(1);
        assertThat(number(get("/badges", token(late)), "$.assignments")).isEqualTo(1);

        String mine = get("/assignments/" + id, token(late));
        assertThat(AssignmentBoardTests.<Boolean>read(mine, "$.canSubmit")).isTrue();
        assertThat(AssignmentBoardTests.<String>read(mine, "$.file.name")).isEqualTo("brief.pdf");
        assertThat(AssignmentBoardTests.<Object>read(mine, "$.stats")).isNull();
        assertThat(AssignmentBoardTests.<Object>read(mine, "$.submissions")).isNull();
        assertThat(AssignmentBoardTests.<List<?>>read(get("/assignments/mine", token(late)), "$")).hasSize(1);
        call(HttpMethod.GET, "/assignments/" + id, token(user("Board out", Role.STUDENT)), null, 403);
    }

    @Test
    void theReminderSkipsThoseWhoSubmitted(@Autowired DeadlineReminder reminder) throws Exception {
        User instructor = user("Due teacher", Role.INSTRUCTOR);
        Cohort cohort = cohort(course("Due", instructor, CourseStatus.PUBLISHED, 1), CohortStatus.IN_PROGRESS, 9);
        User lazy = user("Due lazy", Role.STUDENT);
        User quick = user("Due quick", Role.STUDENT);
        enroll(lazy, cohort);
        enroll(quick, cohort);
        int id = read(post("/cohorts/" + cohort.getId() + "/assignments", token(instructor), """
                {"title":"Soon","description":"d","maxScore":10,"dueAt":"%s","latePolicy":"REJECT_LATE"}"""
                .formatted(LocalDate.now().plusDays(1).atTime(12, 0)), 201), "$.id");
        post("/assignments/" + id + "/submissions", token(quick), "{\"content\":\"x\"}", 201);
        reminder.remind();
        assertThat(get("/notifications", token(lazy))).contains("Soon is due tomorrow");
        assertThat(get("/notifications", token(quick))).doesNotContain("Soon is due tomorrow");
    }

    private static double number(String json, String path) {
        return AssignmentBoardTests.<Number>read(json, path).doubleValue();
    }
}
