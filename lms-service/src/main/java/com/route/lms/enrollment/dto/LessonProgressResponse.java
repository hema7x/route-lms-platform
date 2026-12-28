package com.route.lms.enrollment.dto;

import com.route.lms.enrollment.entity.LessonProgress;

import java.time.LocalDateTime;

public record LessonProgressResponse(Long id, Long enrollmentId, Long lessonId, LocalDateTime completedAt,
                                     int progressPercent) {

    public static LessonProgressResponse from(LessonProgress progress, int progressPercent) {
        return new LessonProgressResponse(progress.getId(), progress.getEnrollment().getId(),
                progress.getLesson().getId(), progress.getCompletedAt(), progressPercent);
    }
}
