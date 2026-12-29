package com.ecommerce.product.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductImageRequest(
        @NotBlank(message = "Image URL is required")
        @Size(max = 500)
        String imageUrl,

        @Size(max = 200)
        String altText,

        int displayOrder,
        boolean primary
) {
}
