package com.route.lms.assistant.service;

import com.route.lms.assistant.client.AssistantClient;
import com.route.lms.assistant.dao.LessonChunk;
import com.route.lms.assistant.dto.AskResponse;
import com.route.lms.assistant.dto.CourseAnswerResponse;
import com.route.lms.assistant.dto.CourseAnswerResponse.Source;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class QuestionService {

    private final LessonRepository lessons;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final QuestionRateLimiter rateLimiter;
    private final CourseSearchService search;
    private final AssistantClient assistant;

    /** Has no transaction, so no database connection waits while the AI answers. */
    public AskResponse askLesson(Long lessonId, String question, Long studentId) {
        Lesson lesson = lessons.findById(lessonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LESSON_NOT_FOUND", "Lesson not found"));
        requireEnrollment(studentId, lesson.getCourse().getId());
        rateLimiter.acquire(studentId);
        return new AskResponse(assistant.answerQuestion(lesson.getTitle(), lesson.getContent(), question));
    }

    /** Sends only the parts of the course that are closest to the question. No transaction, as above. */
    public CourseAnswerResponse askCourse(Long courseId, String question, Long studentId) {
        if (!courses.existsByIdAndStatusNot(courseId, CourseStatus.DRAFT)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course not found");
        }
        requireEnrollment(studentId, courseId);
        rateLimiter.acquire(studentId);
        List<LessonChunk> excerpts = search.search(courseId, question);
        String answer = assistant.answerCourseQuestion(excerpts, question);
        return new CourseAnswerResponse(answer, excerpts.stream()
                .map(chunk -> new Source(chunk.lessonId(), chunk.lessonTitle())).distinct().toList());
    }

    private void requireEnrollment(Long studentId, Long courseId) {
        if (!enrollments.existsByStudentIdAndCohortCourseIdAndStatusNot(studentId, courseId,
                EnrollmentStatus.WITHDRAWN)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_ENROLLED",
                    "You need an enrollment in a cohort of this course");
        }
    }
}
