package com.route.lms.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentSettingsRequest(@NotBlank @Size(max = 1000) String instructions) {
}
