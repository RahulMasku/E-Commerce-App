package com.ecommerce.product.api.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record BatchProductRequest(
        @NotEmpty(message = "Product IDs list must not be empty")
        List<UUID> productIds
) {
}
