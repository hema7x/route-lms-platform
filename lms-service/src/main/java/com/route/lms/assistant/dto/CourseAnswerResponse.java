package com.route.lms.assistant.dto;

import java.util.List;

public record CourseAnswerResponse(String answer, List<Source> sources) {

    public record Source(Long lessonId, String title) {
    }
}
