package com.route.lms.lesson.service;

import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LessonAccess {

    private final LessonRepository lessons;
    private final EnrollmentRepository enrollments;

    @Transactional(readOnly = true)
    public Lesson find(Long lessonId) {
        return lessons.findWithCourseById(lessonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LESSON_NOT_FOUND", "Lesson not found"));
    }

    @Transactional(readOnly = true)
    public Lesson managed(Long lessonId, AuthenticatedUser user) {
        Lesson lesson = find(lessonId);
        if (!user.canManageCourseOf(lesson.getCourse().getInstructor().getId())) {
            throw new AccessDeniedException("Not the instructor of lesson " + lessonId);
        }
        return lesson;
    }

    @Transactional(readOnly = true)
    public Lesson readable(Long lessonId, AuthenticatedUser user) {
        Lesson lesson = find(lessonId);
        if (!user.canManageCourseOf(lesson.getCourse().getInstructor().getId())) {
            requireStudent(user.id(), lesson.getCourse().getId());
        }
        return lesson;
    }

    @Transactional(readOnly = true)
    public Enrollment requireStudent(Long studentId, Long courseId) {
        List<Enrollment> mine = enrollments.findByStudentIdAndCohortCourseId(studentId, courseId).stream()
                .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN)
                .sorted(Comparator.comparing((Enrollment e) -> e.getStatus() != EnrollmentStatus.ACTIVE)
                        .thenComparing(e -> !e.isAccessActive()))
                .toList();
        if (mine.isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_ENROLLED",
                    "You need an enrollment in a cohort of this course");
        }
        requireNotPaused(mine.getFirst());
        return mine.getFirst();
    }

    public static void requireNotPaused(Enrollment enrollment) {
        if (enrollment.getStatus() == EnrollmentStatus.ACTIVE && !enrollment.isAccessActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_PAUSED",
                    "Your instructor paused your access to this group. Your progress and grades are kept");
        }
    }
}
