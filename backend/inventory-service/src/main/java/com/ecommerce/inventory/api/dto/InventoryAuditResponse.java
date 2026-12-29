package com.ecommerce.inventory.api.dto;

import java.time.Instant;
import java.util.UUID;

public record InventoryAuditResponse(
        UUID id,
        UUID productId,
        String action,
        int quantityDelta,
        int totalAfter,
        int reservedAfter,
        String referenceId,
        String actor,
        Instant createdAt
) {
}
