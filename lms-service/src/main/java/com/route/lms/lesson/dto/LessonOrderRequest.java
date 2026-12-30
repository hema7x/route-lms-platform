package com.route.lms.lesson.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record LessonOrderRequest(@NotEmpty List<@NotNull Long> lessonIds) {
}
