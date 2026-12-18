package com.menzo.Product_Service.global.exception;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.menzo.Product_Service.global.dto.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.menzo.Product_Service.controller")
public class GlobalExceptionHandler {

    @ExceptionHandler(CatalogException.class)
    public ResponseEntity<ApiResponse<Object>> handle(CatalogException ex) {
        if (ex.getCode().getStatus().is5xxServerError()) {
            log.error("Catalog request failed [{}]: {}", ex.getCode(), ex.getMessage(), ex);
        } else {
            log.warn("Catalog request rejected [{}]: {}", ex.getCode(), ex.getMessage());
        }
        return ResponseEntity.status(ex.getCode().getStatus())
                .body(ApiResponse.failure(ex.getCode().name(), ex.getMessage(), ex.getErrors(), ex.getData()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> validation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                errors.putIfAbsent(fe.getField(), Objects.requireNonNullElse(fe.getDefaultMessage(), "Invalid value.")));
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed. Please correct the highlighted fields.", errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Object>> constraint(ConstraintViolationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(v -> errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed.", errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> unreadable(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof InvalidFormatException ife && !ife.getPath().isEmpty()) {
            String field = ife.getPath().stream().map(JsonMappingException.Reference::getFieldName)
                    .filter(Objects::nonNull).collect(Collectors.joining("."));
            return build(ErrorCode.VALIDATION_FAILED, "Validation failed. Please correct the highlighted fields.",
                    Map.of(field.isEmpty() ? "body" : field, "Invalid value."));
        }
        return build(ErrorCode.MALFORMED_REQUEST, "The request body is missing or malformed.", null);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ApiResponse<Object>> badParam(Exception ex) {
        String name = ex instanceof MethodArgumentTypeMismatchException m ? m.getName()
                : ((MissingServletRequestParameterException) ex).getParameterName();
        return build(ErrorCode.VALIDATION_FAILED, "Validation failed.", Map.of(name, "Invalid or missing value."));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiResponse<Object>> missingPart(MissingServletRequestPartException ex) {
        return build(ErrorCode.VALIDATION_FAILED, "Please choose at least one image.", Map.of(ex.getRequestPartName(), "Required."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Object>> tooLarge(MaxUploadSizeExceededException ex) {
        return build(ErrorCode.IMAGE_TOO_LARGE, "The upload is too large. Please choose smaller images.", null);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Object>> optimistic(ObjectOptimisticLockingFailureException ex) {
        return build(ErrorCode.VERSION_CONFLICT, "This record was changed by someone else. Please reload and try again.", null);
    }

    @ExceptionHandler({CannotAcquireLockException.class, PessimisticLockingFailureException.class})
    public ResponseEntity<ApiResponse<Object>> lock(Exception ex) {
        log.warn("Lock contention: {}", ex.toString());
        return build(ErrorCode.CONCURRENT_UPDATE, "This record is being updated by someone else. Please try again.", null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Object>> integrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return build(ErrorCode.CONCURRENT_UPDATE, "A conflicting record was just saved. Please reload and try again.", null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> fallback(Exception ex) {
        log.error("Unexpected catalog error", ex);
        return build(ErrorCode.INTERNAL_ERROR, "Something went wrong. Please try again.", null);
    }

    private ResponseEntity<ApiResponse<Object>> build(ErrorCode code, String message, Map<String, String> errors) {
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.failure(code.name(), message, errors, null));
    }
}
