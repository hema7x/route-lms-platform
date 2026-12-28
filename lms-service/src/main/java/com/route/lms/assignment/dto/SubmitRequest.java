package com.route.lms.assignment.dto;

import jakarta.validation.constraints.NotBlank;

/** The answer text or a GitHub link. */
public record SubmitRequest(@NotBlank String content) {
}
