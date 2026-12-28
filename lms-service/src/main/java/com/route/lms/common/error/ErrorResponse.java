package com.route.lms.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/** The one JSON shape of every error. {@code fieldErrors} appears only on validation errors. */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
