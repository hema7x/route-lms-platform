package com.route.lms.assignment.dto;

import jakarta.validation.constraints.NotBlank;

public record SubmitRequest(@NotBlank String content) {
}
