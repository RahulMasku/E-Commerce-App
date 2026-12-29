package com.ecommerce.inventory.api.dto;

import jakarta.validation.constraints.Min;

public record StockAdjustmentRequest(
        @Min(value = 0, message = "Quantity must be >= 0")
        int quantity,
        String reason
) {
}
