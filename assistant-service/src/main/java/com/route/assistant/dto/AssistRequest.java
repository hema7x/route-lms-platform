package com.route.assistant.dto;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

/** The kinds of requests. The JSON field "type" says which one it is. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = AssistRequest.LessonQuestion.class, name = "LESSON_QUESTION"),
        @JsonSubTypes.Type(value = AssistRequest.CourseQuestion.class, name = "COURSE_QUESTION"),
        @JsonSubTypes.Type(value = AssistRequest.FeedbackDraft.class, name = "FEEDBACK_DRAFT")
})
public sealed interface AssistRequest {

    record LessonQuestion(@NotBlank String lessonTitle, @NotBlank String lessonContent, @NotBlank String question)
            implements AssistRequest {
    }

    record CourseQuestion(@NotEmpty List<@Valid Excerpt> excerpts, @NotBlank String question)
            implements AssistRequest {
    }

    record Excerpt(@NotBlank String lessonTitle, @NotBlank String content) {
    }

    record FeedbackDraft(@NotBlank String assignmentDescription, @NotNull @Positive Integer maxScore,
                         @NotBlank String submission) implements AssistRequest {
    }
}
