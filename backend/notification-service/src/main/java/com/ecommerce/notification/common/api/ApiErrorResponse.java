package com.ecommerce.notification.common.api;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        boolean success,
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String correlationId,
        Map<String, String> fieldErrors
) {
}