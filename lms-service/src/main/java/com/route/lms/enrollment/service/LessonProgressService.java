package com.route.lms.enrollment.service;

import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.common.error.ApiException;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.dto.LessonProgressResponse;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.entity.LessonProgress;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.enrollment.repository.LessonProgressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LessonProgressService {

    private final EnrollmentRepository enrollments;
    private final LessonRepository lessons;
    private final LessonProgressRepository progress;

    /** Idempotent: the second call returns the record of the first one. */
    @Transactional
    public LessonProgressResponse complete(Long enrollmentId, Long lessonId, Long studentId) {
        // The lock makes two equal requests run one after the other, so the second finds the first one's record.
        Enrollment enrollment = enrollments.findForUpdateById(enrollmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ENROLLMENT_NOT_FOUND",
                        "Enrollment not found"));
        if (!enrollment.getStudent().getId().equals(studentId)) {
            throw new AccessDeniedException("Not the student of enrollment " + enrollmentId);
        }
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "ENROLLMENT_NOT_ACTIVE", "This enrollment is not active");
        }
        if (enrollment.getCohort().getStatus() != CohortStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_NOT_IN_PROGRESS", "This cohort is not in progress");
        }
        Long courseId = enrollment.getCohort().getCourse().getId();
        Lesson lesson = lessons.findByIdAndCourseId(lessonId, courseId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LESSON_NOT_FOUND",
                        "This course has no such lesson"));

        LessonProgress record = progress.findByEnrollmentIdAndLessonId(enrollmentId, lessonId)
                .orElseGet(() -> progress.saveAndFlush(
                        LessonProgress.builder().enrollment(enrollment).lesson(lesson).build()));
        return LessonProgressResponse.from(record,
                Progress.percent(progress.countByEnrollmentId(enrollmentId), lessons.countByCourseId(courseId)));
    }
}
