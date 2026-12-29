package com.ecommerce.delivery.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record DeliveryFeeRuleRequest(
        @NotNull(message = "Zone ID is required")
        UUID zoneId,

        @NotNull(message = "Method ID is required")
        UUID methodId,

        @NotNull(message = "Base fee is required")
        @DecimalMin(value = "0.00", message = "Base fee must be >= 0")
        BigDecimal baseFee,

        @DecimalMin(value = "0.00", message = "Free delivery threshold must be >= 0")
        BigDecimal freeDeliveryThreshold,

        boolean active
) {
}
