package com.route.lms.report.dto;

import jakarta.validation.constraints.Min;

public record CohortReportQuery(@Min(0) Integer minEnrollments) {

    public CohortReportQuery {
        minEnrollments = minEnrollments == null ? 0 : minEnrollments;
    }
}
