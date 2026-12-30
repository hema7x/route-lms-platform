package com.route.lms.payment.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentRequest(@NotNull Long fileId) {
}
