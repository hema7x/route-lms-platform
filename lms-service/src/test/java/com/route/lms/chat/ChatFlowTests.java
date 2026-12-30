package com.route.lms.chat;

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

class ChatFlowTests extends ApiTest {

    @Test
    void theGroupTalks() throws Exception {
        User instructor = user("Chat teacher", Role.INSTRUCTOR);
        User ali = user("Chat Ali", Role.STUDENT);
        User omar = user("Chat Omar", Role.STUDENT);
        String teacher = token(instructor);
        Cohort cohort = cohort(course("Chat", instructor, CourseStatus.PUBLISHED, 1), CohortStatus.IN_PROGRESS, 9);
        enroll(ali, cohort);
        enroll(omar, cohort);
        String path = "/cohorts/" + cohort.getId() + "/messages";
        post(path, token(ali), "{\"content\":\" \"}", 400);
        post(path, token(user("Chat out", Role.STUDENT)), "{\"content\":\"x\"}", 403);
        int first = read(post(path, token(ali), "{\"content\":\"Hello\"}", 201), "$.id");
        int photo = upload("p.png", "image/png", new byte[]{1}, token(omar));
        post(path, teacher, "{\"fileId\":" + photo + "}", 404);
        int second = read(post(path, token(omar), "{\"fileId\":%d,\"replyToId\":%d}".formatted(photo, first), 201),
                "$.id");

        assertThat(ChatFlowTests.<Integer>read(get("/cohorts", teacher), "$[0].unread")).isEqualTo(2);
        assertThat(ChatFlowTests.<String>read(get("/cohorts", teacher), "$[0].lastMessage.text")).isEqualTo("Photo");
        assertThat(ChatFlowTests.<Integer>read(get("/badges", teacher), "$.groups")).isEqualTo(1);
        post(path + "/seen", teacher, null, 204);
        assertThat(ChatFlowTests.<Integer>read(get("/badges", teacher), "$.groups")).isZero();
        assertThat(ChatFlowTests.<Integer>read(get("/cohorts", token(omar)), "$[0].unread")).isZero();

        post("/messages/" + first + "/reactions/1", teacher, null, 204);
        post("/messages/" + first + "/reactions/1", token(omar), null, 204);
        post("/messages/" + first + "/reactions/9", token(omar), null, 400);
        String chat = get(path, token(omar));
        assertThat(ChatFlowTests.<List<String>>read(chat, "$.messages[0].reactions[0].names")).hasSize(2);
        assertThat(ChatFlowTests.<String>read(chat, "$.messages[1].replyTo.text")).isEqualTo("Hello");
        post("/messages/" + first + "/reactions/1", token(omar), null, 204);
        assertThat(ChatFlowTests.<Boolean>read(get(path, token(omar)), "$.messages[0].reactions[0].mine")).isFalse();
        assertThat(ChatFlowTests.<List<?>>read(get("/cohorts/" + cohort.getId() + "/files", token(ali)), "$"))
                .hasSize(1);

        call(HttpMethod.DELETE, "/messages/" + second, token(ali), null, 403);
        call(HttpMethod.DELETE, "/messages/" + first, teacher, null, 204);
        String left = get(path, token(ali));
        assertThat(ChatFlowTests.<List<?>>read(left, "$.messages")).hasSize(1);
        assertThat(ChatFlowTests.<Object>read(left, "$.messages[0].replyTo")).isNull();
        assertThat(ChatFlowTests.<List<?>>read(get("/notifications", teacher), "$")).hasSize(1);
    }
}
