package com.route.lms.assignment.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.route.lms.assignment.entity.LatePolicy;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** maxScore stops at 999 because the schema stores scores as NUMBER(5,2). */
public record CreateAssignmentRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank String description,
        @NotNull @Min(1) @Max(999) Integer maxScore,
        @NotNull LocalDateTime dueAt,
        @NotNull LatePolicy latePolicy,
        @Min(0) @Max(50) Integer penaltyPercent) {

    @JsonIgnore
    @AssertTrue(message = "penaltyPercent is required when latePolicy is FIXED_PENALTY")
    public boolean isPenaltyPresent() {
        return latePolicy != LatePolicy.FIXED_PENALTY || penaltyPercent != null;
    }
}
