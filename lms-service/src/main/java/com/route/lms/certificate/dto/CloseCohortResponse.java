package com.route.lms.certificate.dto;

import com.route.lms.cohort.entity.CohortStatus;

/** Every student who passed got a certificate. */
public record CloseCohortResponse(Long cohortId, CohortStatus status, int passed, int failed) {
}
