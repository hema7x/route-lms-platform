package com.route.lms.assistant.service;

import com.route.lms.assistant.client.AssistantClient;
import com.route.lms.assistant.dto.AskResponse;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LessonQuestionService {

    private final LessonRepository lessons;
    private final EnrollmentRepository enrollments;
    private final QuestionRateLimiter rateLimiter;
    private final AssistantClient assistant;

    /** Has no transaction, so no database connection waits while the AI answers. */
    public AskResponse ask(Long lessonId, String question, Long studentId) {
        Lesson lesson = lessons.findById(lessonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LESSON_NOT_FOUND", "Lesson not found"));
        if (!enrollments.existsByStudentIdAndCohortCourseIdAndStatusNot(studentId, lesson.getCourse().getId(),
                EnrollmentStatus.WITHDRAWN)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_ENROLLED",
                    "You need an enrollment in a cohort of this course");
        }
        rateLimiter.acquire(studentId);
        return new AskResponse(assistant.answerQuestion(lesson.getTitle(), lesson.getContent(), question));
    }
}
