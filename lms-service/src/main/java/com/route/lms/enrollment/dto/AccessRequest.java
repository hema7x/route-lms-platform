package com.route.lms.enrollment.dto;

import jakarta.validation.constraints.NotNull;

public record AccessRequest(@NotNull Boolean active) {
}
