package com.route.lms.lesson;

import com.route.lms.ApiTest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.file.entity.StoredFile;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LessonFlowTests extends ApiTest {

    private static final byte[] BYTES = {1, 2, 3};

    private Course course;
    private Cohort cohort;
    private Enrollment enrollment;
    private String teacher;
    private String otherTeacher;
    private String student;
    private String outsider;
    private Long first;

    @BeforeEach
    void setUp() {
        User instructor = user("Teacher", Role.INSTRUCTOR);
        User learner = user("Learner", Role.STUDENT);
        teacher = token(instructor);
        student = token(learner);
        otherTeacher = token(user("Other teacher", Role.INSTRUCTOR));
        outsider = token(user("Outsider", Role.STUDENT));
        course = course("Lessons", instructor, CourseStatus.PUBLISHED, 3);
        cohort = cohort(course, CohortStatus.IN_PROGRESS, 5);
        enrollment = enroll(learner, cohort);
        first = lessonId(course, 1);
    }

    @Test
    void aLessonHoldsVideoFilesAndAQuiz() throws Exception {
        int video = upload("intro.mp4", "video/mp4", BYTES, teacher);
        int pdf = upload("notes.pdf", "application/pdf", BYTES, teacher);
        put("/lessons/" + first + "/video", teacher, "{\"fileId\":" + pdf + "}", 422);
        put("/lessons/" + first + "/video", otherTeacher, "{\"fileId\":" + video + "}", 403);
        put("/lessons/" + first + "/video", teacher, "{\"fileId\":" + video + "}", 204);
        post("/lessons/" + first + "/files", teacher, "{\"fileIds\":[" + pdf + "]}", 204);
        post("/lessons/" + first + "/files", teacher, "{\"fileIds\":[999999999]}", 404);
        post("/lessons/" + first + "/quiz-questions", teacher,
                "{\"question\":\"Q\",\"options\":[\"a\",\"b\"],\"answerIndex\":2}", 400);
        post("/lessons/" + first + "/quiz-questions", teacher,
                "{\"question\":\"Q\",\"options\":[\"a\",\"b\"],\"answerIndex\":1}", 204);

        String page = get("/lessons/" + first, student);
        assertThat(LessonFlowTests.<String>read(page, "$.video.name")).isEqualTo("intro.mp4");
        assertThat(LessonFlowTests.<List<String>>read(page, "$.files[*].name")).containsExactly("notes.pdf");
        assertThat(LessonFlowTests.<Object>read(page, "$.quiz[0].answerIndex")).isNull();
        assertThat(LessonFlowTests.<Boolean>read(page, "$.canComplete")).isTrue();
        assertThat(LessonFlowTests.<List<Boolean>>read(page, "$.outline[*].video"))
                .containsExactly(true, false, false);
        assertThat(LessonFlowTests.<Integer>read(get("/lessons/" + first, teacher), "$.quiz[0].answerIndex"))
                .isEqualTo(1);
        assertThat(get("/notifications", student)).contains("New video in", "New file in");

        post("/lessons/" + first + "/quiz-attempts", student, "{\"answers\":[0,1]}", 422);
        assertThat(LessonFlowTests.<Integer>read(post("/lessons/" + first + "/quiz-attempts", student,
                "{\"answers\":[0]}", 200), "$.correct")).isZero();
        post("/lessons/" + first + "/quiz-attempts", student, "{\"answers\":[1]}", 200);
        assertThat(LessonFlowTests.<List<Boolean>>read(get("/lessons/" + first, student), "$.attempt.right"))
                .containsExactly(true);

        call(HttpMethod.DELETE, "/lessons/" + first + "/files/" + pdf, teacher, null, 204);
        put("/lessons/" + first + "/video", teacher, "{\"link\":\"https://example.com/x\"}", 422);
        put("/lessons/" + first + "/video", teacher,
                "{\"link\":\"https://drive.google.com/drive/folders/1AbCdEfGhIjKlMnOpQrStUvWxYz012345\"}", 422);
        put("/lessons/" + first + "/video", teacher,
                "{\"link\":\"https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUvWxYz012345/view?usp=sharing\"}", 204);
        assertThat(LessonFlowTests.<String>read(get("/lessons/" + first, student), "$.driveId"))
                .isEqualTo("1AbCdEfGhIjKlMnOpQrStUvWxYz012345");
        assertThat(LessonFlowTests.<List<String>>read(get("/learning/videos", student), "$[*].driveId"))
                .containsExactly("1AbCdEfGhIjKlMnOpQrStUvWxYz012345");
        assertThat(LessonFlowTests.<List<?>>read(get("/learning/videos", outsider), "$")).isEmpty();
        put("/lessons/" + first + "/video", teacher, "{\"link\":\"https://youtu.be/dQw4w9WgXcQ\"}", 204);
        String changed = get("/lessons/" + first, student);
        assertThat(LessonFlowTests.<String>read(changed, "$.youtubeId")).isEqualTo("dQw4w9WgXcQ");
        assertThat(LessonFlowTests.<Object>read(changed, "$.driveId")).isNull();
        assertThat(LessonFlowTests.<Object>read(changed, "$.video")).isNull();
        assertThat(LessonFlowTests.<List<?>>read(changed, "$.files")).isEmpty();
        assertThat(em.find(StoredFile.class, (long) pdf)).isNull();
        assertThat(em.find(StoredFile.class, (long) video)).isNull();
    }

    @Test
    void onlyActiveStudentsReadLessons() throws Exception {
        assertThat(call(HttpMethod.GET, "/lessons/" + first, outsider, null, 403)).contains("NOT_ENROLLED");
        assertThat(get("/courses/" + course.getId(), outsider)).doesNotContain("Content 1");
        assertThat(get("/courses/" + course.getId(), student)).contains("Content 1");

        String access = "/enrollments/" + enrollment.getId() + "/access";
        call(HttpMethod.PATCH, access, student, "{\"active\":false}", 403);
        call(HttpMethod.PATCH, access, otherTeacher, "{\"active\":false}", 403);
        call(HttpMethod.PATCH, access, teacher, "{\"active\":false}", 200);
        assertThat(call(HttpMethod.GET, "/lessons/" + first, student, null, 403)).contains("ACCESS_PAUSED");
        assertThat(get("/courses/" + course.getId(), student)).doesNotContain("Content 1");
        post("/enrollments/" + enrollment.getId() + "/lessons/" + first + "/complete", student, null, 403);
        call(HttpMethod.GET, "/cohorts/" + cohort.getId() + "/messages", student, null, 403);
        assertThat(LessonFlowTests.<Boolean>read(get("/learning", student), "$[0].accessActive")).isFalse();
        assertThat(LessonFlowTests.<List<?>>read(get("/learning/videos", student), "$")).isEmpty();
        call(HttpMethod.PATCH, access, teacher, "{\"active\":true}", 200);
        get("/lessons/" + first, student);
    }

    @Test
    void editingKeepsTheOrderAndClearsTheCache() throws Exception {
        Long second = lessonId(course, 2);
        Long third = lessonId(course, 3);
        put("/lessons/" + first, teacher, "{\"title\":\"Renamed\",\"content\":\"New text\",\"durationMinutes\":7}", 204);
        put("/courses/" + course.getId() + "/lesson-order", teacher,
                "{\"lessonIds\":[%d,%d]}".formatted(third, first), 422);
        put("/courses/" + course.getId() + "/lesson-order", teacher,
                "{\"lessonIds\":[%d,%d,%d]}".formatted(third, first, second), 204);
        assertThat(LessonFlowTests.<List<String>>read(get("/courses/" + course.getId(), student),
                "$.lessons[*].title")).containsExactly("Lesson 3", "Renamed", "Lesson 2");

        post("/enrollments/" + enrollment.getId() + "/lessons/" + second + "/complete", student, null, 200);
        call(HttpMethod.DELETE, "/lessons/" + second, otherTeacher, null, 403);
        call(HttpMethod.DELETE, "/lessons/" + second, teacher, null, 204);
        call(HttpMethod.DELETE, "/lessons/" + third, teacher, null, 204);
        assertThat(call(HttpMethod.DELETE, "/lessons/" + first, teacher, null, 409)).contains("LAST_LESSON");
        assertThat(LessonFlowTests.<Integer>read(get("/learning", student), "$[0].lessons")).isEqualTo(1);
    }

    @Test
    void questionsReachTheInstructorAndNotesStayPrivate() throws Exception {
        int post = read(post("/lessons/" + first + "/posts", student, "{\"content\":\"Why?\"}", 201), "$.id");
        post("/lessons/" + first + "/posts", outsider, "{\"content\":\"Hi\"}", 403);
        post("/lessons/" + first + "/posts", student, "{\"content\":\" \"}", 400);
        assertThat(LessonFlowTests.<List<?>>read(get("/teaching/home", teacher), "$.toAnswer")).hasSize(1);
        post("/posts/" + post + "/replies", teacher, "{\"content\":\"Because\"}", 201);
        assertThat(LessonFlowTests.<List<?>>read(get("/teaching/home", teacher), "$.toAnswer")).isEmpty();
        String posts = get("/lessons/" + first + "/posts", student);
        assertThat(LessonFlowTests.<String>read(posts, "$[0].replies[0].content")).isEqualTo("Because");
        assertThat(LessonFlowTests.<Boolean>read(posts, "$[0].replies[0].instructor")).isTrue();
        assertThat(get("/notifications", student)).contains("replied to your question");

        put("/lessons/" + first + "/note", student, "{\"content\":\"mine\"}", 204);
        put("/lessons/" + first + "/note", student, "{\"content\":\"mine again\"}", 204);
        assertThat(LessonFlowTests.<String>read(get("/lessons/" + first, student), "$.note")).isEqualTo("mine again");
        assertThat(get("/lessons/" + first, teacher)).doesNotContain("mine again");
    }

    private void put(String path, String token, String json, int status) throws Exception {
        call(HttpMethod.PUT, path, token, json, status);
    }
}
