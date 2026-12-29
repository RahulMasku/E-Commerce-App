package com.ecommerce.notification.common.api;

import org.slf4j.MDC;

import java.time.Instant;

public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        Instant timestamp,
        String correlationId
) {
    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, message, data, Instant.now(), MDC.get("correlationId"));
    }

    public static <T> ApiResponse<T> ok(T data) {
        return ok(data, "Success");
    }
}