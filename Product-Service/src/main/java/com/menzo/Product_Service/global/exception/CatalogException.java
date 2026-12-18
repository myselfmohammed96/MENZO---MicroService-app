package com.menzo.Product_Service.global.exception;

import lombok.Getter;
import java.util.Map;

@Getter
public class CatalogException extends RuntimeException {

    private final ErrorCode code;
    private Object data;
    private Map<String, String> errors = Map.of();

    public CatalogException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public CatalogException(ErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public CatalogException withData(Object data) {
        this.data = data;
        return this;
    }

    public CatalogException withErrors(Map<String, String> errors) {
        this.errors = errors == null ? Map.of() : errors;
        return this;
    }

    public static CatalogException invalid(String field, String message) {
        return new CatalogException(ErrorCode.VALIDATION_FAILED, "Validation failed. Please correct the highlighted fields.")
                .withErrors(Map.of(field, message));
    }
}
