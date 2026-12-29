package com.ecommerce.inventory.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateInventoryRequest(
        @NotNull(message = "Product ID is required")
        UUID productId,

        @Min(value = 0, message = "Total quantity must be >= 0")
        int totalQuantity,

        @Min(value = 0, message = "Low stock threshold must be >= 0")
        Integer lowStockThreshold
) {
}
