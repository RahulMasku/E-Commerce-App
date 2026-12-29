package com.ecommerce.product.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CategoryRequest(
        @NotBlank(message = "Category name is required")
        @Size(min = 2, max = 120)
        String name,

        @NotBlank(message = "Category slug is required")
        @Size(min = 2, max = 140)
        String slug,

        String description,
        UUID parentId
) {
}
