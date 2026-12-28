package com.route.lms.cohort.dto;

import com.route.lms.cohort.entity.CohortStatus;
import jakarta.validation.constraints.NotNull;

public record ChangeCohortStatusRequest(@NotNull CohortStatus status) {
}
