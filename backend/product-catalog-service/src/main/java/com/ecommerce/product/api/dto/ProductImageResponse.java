package com.ecommerce.product.api.dto;

import java.time.Instant;
import java.util.UUID;

public record ProductImageResponse(
        UUID id,
        String imageUrl,
        String altText,
        int displayOrder,
        boolean primary,
        Instant createdAt
) {
}
