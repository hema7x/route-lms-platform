package com.route.lms.assistant.dto;

import java.util.List;

/** The sources are the lessons whose text was sent to the model, the closest to the question first. */
public record CourseAnswerResponse(String answer, List<Source> sources) {

    public record Source(Long lessonId, String title) {
    }
}
