package com.ecommerce.product.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String sku,
        String name,
        String slug,
        String description,
        String brand,
        BigDecimal price,
        String currency,
        UUID categoryId,
        String categoryName,
        String imageUrl,
        boolean active,
        List<ProductImageResponse> images,
        Instant createdAt,
        Instant updatedAt
) {
}
