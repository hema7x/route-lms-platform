package com.route.lms.course.dto;

import java.time.LocalDateTime;
import java.util.List;

public record TeachingHomeResponse(long students, Double rating, List<ToGrade> toGrade, List<ToAnswer> toAnswer) {

    public record ToGrade(Long submissionId, Long assignmentId, String studentName, String title, boolean late) {
    }

    public record ToAnswer(Long lessonId, String content, String studentName, LocalDateTime createdAt) {
    }
}
