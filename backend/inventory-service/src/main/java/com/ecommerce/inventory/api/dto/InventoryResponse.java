package com.ecommerce.inventory.api.dto;

import java.time.Instant;
import java.util.UUID;

public record InventoryResponse(
        UUID productId,
        int totalQuantity,
        int reservedQuantity,
        int availableQuantity,
        int lowStockThreshold,
        boolean inStock,
        boolean lowStock,
        Instant updatedAt
) {
}
