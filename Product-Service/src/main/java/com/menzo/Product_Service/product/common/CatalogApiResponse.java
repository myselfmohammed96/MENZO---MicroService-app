//package com.menzo.Product_Service.product.common;
//
//import com.fasterxml.jackson.annotation.JsonInclude;
//
//import java.time.Instant;
//import java.util.Map;
//
//@JsonInclude(JsonInclude.Include.NON_NULL)
//public record CatalogApiResponse<T>(boolean success, String code, String message, T data, Map<String, String> errors, Instant timestamp) {
//
//    public static <T> CatalogApiResponse<T> success(String code, String message, T data) {
//        return new CatalogApiResponse<>(true, code, message, data, null, Instant.now());
//    }
//
//    public static <T> CatalogApiResponse<T> failure(String code, String message, Map<String, String> errors, T data) {
//        return new CatalogApiResponse<>(false, code, message, data, (errors == null || errors.isEmpty()) ? null : errors, Instant.now());
//    }
//}
