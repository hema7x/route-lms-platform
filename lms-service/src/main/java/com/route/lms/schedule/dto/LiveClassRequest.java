package com.route.lms.schedule.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record LiveClassRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull @Future LocalDateTime startsAt,
        @NotNull @Size(max = 500) @Pattern(regexp = "https://\\S+\\.\\S+", message = "must start with https://")
        String url) {
}
