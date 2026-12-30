package com.route.lms.lesson.dto;

import com.route.lms.file.dto.FileResponse;

import java.util.List;

public record LessonPageResponse(Long id, Long courseId, String courseTitle, String art, String title, String content,
                                 int durationMinutes, FileResponse video, String youtubeId, String driveId,
                                 List<FileResponse> files, List<Question> quiz, QuizResult attempt, String note, long posts, Long enrollmentId,
                                 boolean manager, boolean canComplete, List<LessonOutline> outline) {

    public record Question(Long id, String question, List<String> options, Integer answerIndex) {
    }

    public record QuizResult(List<Integer> answers, List<Boolean> right, int correct) {
    }
}
