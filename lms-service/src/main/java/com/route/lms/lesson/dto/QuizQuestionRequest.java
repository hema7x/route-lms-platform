package com.route.lms.lesson.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuizQuestionRequest(
        @NotBlank @Size(max = 500) String question,
        @NotNull @Size(min = 2, max = 4) List<@NotBlank @Size(max = 300) String> options,
        @NotNull @Min(0) Integer answerIndex) {

    @JsonIgnore
    @AssertTrue(message = "answerIndex must point to one of the options")
    public boolean isAnswerPresent() {
        return options == null || answerIndex == null || answerIndex < options.size();
    }
}
