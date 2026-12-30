package com.route.lms.lesson.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TextRequest(@NotBlank @Size(max = 1000) String content) {
}
