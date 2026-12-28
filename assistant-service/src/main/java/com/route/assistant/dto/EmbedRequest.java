package com.route.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 100 is the most texts Gemini accepts in one request. */
public record EmbedRequest(@NotEmpty @Size(max = 100) List<@NotBlank String> texts) {
}
