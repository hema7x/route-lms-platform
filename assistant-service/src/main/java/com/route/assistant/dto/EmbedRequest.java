package com.route.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record EmbedRequest(@NotEmpty @Size(max = 100) List<@NotBlank String> texts) {
}
