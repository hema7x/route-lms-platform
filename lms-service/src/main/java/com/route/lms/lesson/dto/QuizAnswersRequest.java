package com.route.lms.lesson.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuizAnswersRequest(@NotEmpty @Size(max = 100) List<@NotNull Integer> answers) {
}
