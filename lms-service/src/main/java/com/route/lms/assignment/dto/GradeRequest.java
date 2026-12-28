package com.route.lms.assignment.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record GradeRequest(
        @NotNull @PositiveOrZero @Digits(integer = 3, fraction = 2) BigDecimal score,
        @NotBlank String feedback) {
}
