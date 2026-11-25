package com.fleetflow.common;

import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private ResponseEntity<ApiError> build(HttpStatusCode status, String code, String message, List<String> details) {
        return ResponseEntity.status(status)
                .body(new ApiError(code, message, MDC.get("correlationId"), Instant.now(), details));
    }

    @ExceptionHandler(Errors.NotFound.class)
    ResponseEntity<ApiError> notFound(Errors.NotFound e) {
        return build(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", e.getMessage(), List.of());
    }

    @ExceptionHandler(Errors.Conflict.class)
    ResponseEntity<ApiError> conflict(Errors.Conflict e) {
        return build(HttpStatus.CONFLICT, "CONFLICT", e.getMessage(), List.of());
    }

    @ExceptionHandler(Errors.BusinessRule.class)
    ResponseEntity<ApiError> rule(Errors.BusinessRule e) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "BUSINESS_RULE_VIOLATION", e.getMessage(), List.of());
    }

    @ExceptionHandler(Errors.Unauthorized.class)
    ResponseEntity<ApiError> unauthorized(Errors.Unauthorized e) {
        return build(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED", e.getMessage(), List.of());
    }

    @ExceptionHandler(Errors.TenantContextRequired.class)
    ResponseEntity<ApiError> tenantRequired(Errors.TenantContextRequired e) {
        return build(HttpStatus.BAD_REQUEST, "TENANT_CONTEXT_REQUIRED", e.getMessage(), List.of());
    }

    @ExceptionHandler(Errors.EmailNotVerified.class)
    ResponseEntity<ApiError> emailNotVerified(Errors.EmailNotVerified e) {
        return build(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", e.getMessage(), List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> denied(AccessDeniedException e) {
        return build(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Access denied", List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException e) {
        List<String> details = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage()).toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed", details);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiError> unreadable(Exception e) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Malformed request", List.of());
    }

    @ExceptionHandler({HttpRequestMethodNotSupportedException.class, HttpMediaTypeNotSupportedException.class,
            NoResourceFoundException.class, MissingServletRequestParameterException.class})
    ResponseEntity<ApiError> mvc(Exception e) {
        HttpStatusCode status = ((ErrorResponse) e).getStatusCode();
        String code = status.value() == 404 ? "RESOURCE_NOT_FOUND" : "BAD_REQUEST";
        return build(status, code, status.value() == 404 ? "Resource not found" : "Unsupported or incomplete request", List.of());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ApiError> optimistic(OptimisticLockingFailureException e) {
        return build(HttpStatus.CONFLICT, "CONFLICT", "The resource was modified concurrently; refresh and retry", List.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrity(DataIntegrityViolationException e) {
        log.warn("Data integrity violation: {}", e.getMostSpecificCause().getMessage());
        return build(HttpStatus.CONFLICT, "CONFLICT", "The operation conflicts with existing data", List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> other(Exception e) {
        log.error("Unhandled error", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected error", List.of());
    }
}
