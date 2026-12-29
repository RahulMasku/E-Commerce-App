package com.ecommerce.product.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductRequest(
        @NotBlank(message = "SKU is required")
        @Size(min = 2, max = 64)
        String sku,

        @NotBlank(message = "Product name is required")
        @Size(min = 2, max = 200)
        String name,

        @NotBlank(message = "Product slug is required")
        @Size(min = 2, max = 220)
        String slug,

        String description,

        @Size(max = 100)
        String brand,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be positive")
        BigDecimal price,

        @Size(min = 3, max = 3)
        String currency,

        @NotNull(message = "Category ID is required")
        UUID categoryId,

        @Size(max = 500)
        String imageUrl
) {
}
