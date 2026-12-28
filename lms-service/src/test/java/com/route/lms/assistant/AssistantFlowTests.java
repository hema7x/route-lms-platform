package com.route.lms.assistant;

import com.route.lms.IntegrationTest;
import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.LatePolicy;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;
import com.route.lms.assistant.client.AssistantClient;
import com.route.lms.assistant.client.Embeddings;
import com.route.lms.auth.service.TokenService;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class AssistantFlowTests {

    private static final ApiException DOWN =
            new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ASSISTANT_UNAVAILABLE", "down");

    @MockitoBean AssistantClient assistant;
    @Autowired MockMvc mvc;
    @Autowired TokenService tokens;
    @Autowired EntityManager em;

    private User teacher;
    private User student;
    private Lesson lesson;
    private Enrollment enrollment;
    private Assignment assignment;

    @BeforeEach
    void setUp() {
        teacher = user("teacher", Role.INSTRUCTOR);
        student = user("student", Role.STUDENT);
        lesson = Lesson.builder().title("Classes").content("A class is a blueprint.").orderIndex(1)
                .durationMinutes(5).build();
        Course course = Course.builder().title("Zz Assistant course").description("d")
                .level(CourseLevel.BEGINNER).status(CourseStatus.PUBLISHED).instructor(teacher).build();
        course.addLesson(lesson);
        save(course);
        Cohort cohort = save(Cohort.builder().course(course).name("Zz").startDate(LocalDate.of(2027, 2, 1))
                .endDate(LocalDate.of(2027, 4, 1)).capacity(50).status(CohortStatus.IN_PROGRESS).build());
        enrollment = save(Enrollment.builder().cohort(cohort).student(student).build());
        assignment = save(Assignment.builder().cohort(cohort).title("T").description("Write a loop").maxScore(20)
                .dueAt(LocalDateTime.now()).latePolicy(LatePolicy.REJECT_LATE).build());
    }

    @Test
    void enrolledStudentAsksUpToTheLimit() throws Exception {
        when(assistant.answerQuestion("Classes", "A class is a blueprint.", "What is a class?"))
                .thenReturn("A blueprint.");
        for (int i = 0; i < 10; i++) {
            ask(student, "What is a class?").andExpect(status().isOk())
                    .andExpect(jsonPath("$.answer").value("A blueprint."));
        }
        ask(student, "What is a class?").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void othersCannotAsk() throws Exception {
        ask(user("stranger", Role.STUDENT), "q").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));
        ask(teacher, "q").andExpect(status().isForbidden());
        ask(student, " ").andExpect(status().isBadRequest());
        enrollment.setStatus(EnrollmentStatus.WITHDRAWN);
        em.flush();
        ask(student, "q").andExpect(status().isForbidden());
    }

    @Test
    void aDownAssistantIs503() throws Exception {
        when(assistant.answerQuestion(any(), any(), any())).thenThrow(DOWN);
        ask(student, "q").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ASSISTANT_UNAVAILABLE"));
    }

    @Test
    void aCourseQuestionSendsOnlyTheClosestPartsOfThatCourse() throws Exception {
        Course course = lesson.getCourse();
        for (int i = 2; i <= 8; i++) {
            save(lesson(course, i, "topic" + i));
        }
        Course other = save(Course.builder().title("Zz Other course").description("d").level(CourseLevel.BEGINNER)
                .status(CourseStatus.PUBLISHED).instructor(teacher).build());
        save(lesson(other, 1, "topic7"));
        // topicN points in the direction of N * N degrees, so 6 is a little closer to 7 than 8 is.
        when(assistant.embed(any())).thenAnswer(call -> {
            List<String> texts = call.getArgument(0);
            return new Embeddings("test-model", texts.stream().map(AssistantFlowTests::vector).toList());
        });
        when(assistant.answerCourseQuestion(any(), any())).thenReturn("From topic7.");

        for (int i = 0; i < 2; i++) {
            askCourse(student, course.getId(), "topic7?").andExpect(status().isOk())
                    .andExpect(jsonPath("$.answer").value("From topic7."))
                    .andExpect(jsonPath("$.sources[*].title").value(
                            contains("L topic7", "L topic6", "L topic8", "L topic5", "L topic4")));
        }

        // Two questions, but the lessons were embedded only once.
        verify(assistant, times(2)).embed(List.of("topic7?"));
        verify(assistant, times(3)).embed(any());
    }

    @Test
    void courseQuestionsNeedAnEnrollmentAndAVisibleCourse() throws Exception {
        Course course = lesson.getCourse();
        askCourse(user("stranger", Role.STUDENT), course.getId(), "q").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ENROLLED"));
        askCourse(teacher, course.getId(), "q").andExpect(status().isForbidden());
        askCourse(student, -1L, "q").andExpect(status().isNotFound());
        course.setStatus(CourseStatus.DRAFT);
        em.flush();
        askCourse(student, course.getId(), "q").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
        verifyNoInteractions(assistant);
    }

    @Test
    void draftsRunFiveAtATimeOnVirtualThreadsAndSurviveAFailure() throws Exception {
        List<Submission> ungraded = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            ungraded.add(submission("answer " + i, SubmissionStatus.SUBMITTED));
        }
        Submission graded = submission("graded", SubmissionStatus.GRADED);
        AtomicInteger running = new AtomicInteger();
        AtomicInteger most = new AtomicInteger();
        AtomicBoolean virtual = new AtomicBoolean(true);
        when(assistant.draftFeedback(any(), anyInt(), any())).thenAnswer(call -> {
            most.accumulateAndGet(running.incrementAndGet(), Math::max);
            virtual.compareAndSet(true, Thread.currentThread().isVirtual());
            Thread.sleep(150);
            running.decrementAndGet();
            if (call.getArgument(2).equals("answer 3")) {
                throw DOWN;
            }
            return "draft for " + call.getArgument(2);
        });

        draft(teacher).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(12))
                .andExpect(jsonPath("$.succeeded").value(11)).andExpect(jsonPath("$.failed").value(1));

        assertThat(most).hasValue(5);
        assertThat(virtual).isTrue();
        assertThat(savedDraft(ungraded.getFirst())).isEqualTo("draft for answer 1");
        assertThat(savedDraft(ungraded.get(2))).isNull();
        assertThat(savedDraft(ungraded.getLast())).isEqualTo("draft for answer 12");
        assertThat(savedDraft(graded)).isNull();
    }

    @Test
    void onlyTheCourseInstructorDraftsFeedback() throws Exception {
        draft(user("teacher2", Role.INSTRUCTOR)).andExpect(status().isForbidden());
        draft(user("admin", Role.ADMIN)).andExpect(status().isForbidden());
        draft(teacher).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
    }

    private String savedDraft(Submission submission) {
        return em.find(Submission.class, submission.getId()).getAiFeedbackDraft();
    }

    private Submission submission(String content, SubmissionStatus status) {
        return save(Submission.builder().assignment(assignment).content(content).status(status)
                .student(user(content.replace(' ', '-'), Role.STUDENT)).build());
    }

    private ResultActions ask(User user, String question) throws Exception {
        return mvc.perform(post("/api/v1/lessons/" + lesson.getId() + "/ask")
                .header("Authorization", "Bearer " + tokens.issueAccessToken(user))
                .contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"" + question + "\"}"));
    }

    private ResultActions askCourse(User user, Long courseId, String question) throws Exception {
        return mvc.perform(post("/api/v1/courses/" + courseId + "/ask")
                .header("Authorization", "Bearer " + tokens.issueAccessToken(user))
                .contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"" + question + "\"}"));
    }

    private static Lesson lesson(Course course, int order, String topic) {
        return Lesson.builder().course(course).title("L " + topic).content("About " + topic + ".").orderIndex(order)
                .durationMinutes(5).build();
    }

    private static float[] vector(String text) {
        Matcher topic = Pattern.compile("topic(\\d)").matcher(text);
        double angle = topic.find() ? Math.toRadians(Math.pow(Integer.parseInt(topic.group(1)), 2)) : Math.PI;
        float[] vector = new float[768];
        vector[0] = (float) Math.cos(angle);
        vector[1] = (float) Math.sin(angle);
        return vector;
    }

    private ResultActions draft(User user) throws Exception {
        return mvc.perform(post("/api/v1/assignments/" + assignment.getId() + "/ai-feedback")
                .header("Authorization", "Bearer " + tokens.issueAccessToken(user)));
    }

    private User user(String name, Role role) {
        return save(User.builder().fullName("Zz " + name).email("assistant-" + name + "@example.test")
                .password("unused").role(role).build());
    }

    private <T> T save(T entity) {
        em.persist(entity);
        em.flush();
        return entity;
    }
}
