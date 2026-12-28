package com.route.lms.common.error;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleApi(ApiException e, HttpServletRequest request) {
        return build(e.getStatus(), e.getCode(), e.getMessage(), request, null);
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e, HttpServletRequest request) {
        List<ErrorResponse.FieldError> fieldErrors = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new ErrorResponse.FieldError(error.getField(),
                        // A failed conversion has a default message full of Java class names.
                        error.isBindingFailure() ? "has an invalid value" : error.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "The request is not valid", request, fieldErrors);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErrorResponse> handleUnreadable(Exception e, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "The request could not be read", request, null);
    }

    /** Two requests raced past a check and a database constraint stopped the second one. */
    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleConflict(DataIntegrityViolationException e, HttpServletRequest request) {
        log.warn("Constraint violation on {} {}", request.getMethod(), request.getRequestURI(), e);
        return build(HttpStatus.CONFLICT, "CONFLICT", "The request conflicts with existing data", request, null);
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleConcurrentChange(OptimisticLockingFailureException e,
                                                         HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "CONCURRENT_CHANGE", "Someone changed this at the same time. Try again",
                request, null);
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException e, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Wrong email or password", request, null);
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException e, HttpServletRequest request) {
        // For example the database went down during login: that is our fault, not a wrong password.
        if (e instanceof AuthenticationServiceException) {
            return handleUnexpected(e, request);
        }
        return build(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "A valid access token is required", request, null);
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException e, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not allowed to do this", request, null);
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleUnexpected(Exception e, HttpServletRequest request) {
        // Spring's own web errors (unknown route, wrong method, ...) already know their status.
        if (e instanceof org.springframework.web.ErrorResponse webError && webError.getStatusCode().is4xxClientError()) {
            HttpStatus status = HttpStatus.valueOf(webError.getStatusCode().value());
            return ResponseEntity.status(status).headers(webError.getHeaders())
                    .body(body(status, status.name(), status.getReasonPhrase(), request, null));
        }
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong", request, null);
    }

    private static ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message,
                                                       HttpServletRequest request,
                                                       List<ErrorResponse.FieldError> fieldErrors) {
        return ResponseEntity.status(status).body(body(status, code, message, request, fieldErrors));
    }

    private static ErrorResponse body(HttpStatus status, String code, String message, HttpServletRequest request,
                                      List<ErrorResponse.FieldError> fieldErrors) {
        return new ErrorResponse(Instant.now(), status.value(), code, message, request.getRequestURI(), fieldErrors);
    }
}
