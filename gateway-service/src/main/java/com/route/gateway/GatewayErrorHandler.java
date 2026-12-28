package com.route.gateway;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

import java.time.Instant;

/** Answers in the same JSON shape as lms-service when lms-service cannot be reached. */
@RestControllerAdvice
public class GatewayErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorHandler.class);

    public record ErrorResponse(Instant timestamp, int status, String code, String message, String path) {
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleUnreachable(ResourceAccessException e, HttpServletRequest request) {
        log.warn("lms-service cannot be reached: {}", e.getMessage());
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(new ErrorResponse(Instant.now(), status.value(), "LMS_UNAVAILABLE",
                "The service is not available right now", request.getRequestURI()));
    }
}
