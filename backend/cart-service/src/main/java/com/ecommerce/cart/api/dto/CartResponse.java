package com.ecommerce.cart.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CartResponse(
        UUID customerId,
        List<CartItemResponse> items,
        int itemCount,
        int totalQuantity,
        BigDecimal subtotal,
        String currency,
        boolean hasUnavailableItems,
        Instant updatedAt
) {
    public record CartItemResponse(
            UUID productId,
            String sku,
            String productName,
            BigDecimal unitPrice,
            String currency,
            String imageUrl,
            int quantity,
            BigDecimal lineTotal,
            boolean available
    ) {
    }
}
