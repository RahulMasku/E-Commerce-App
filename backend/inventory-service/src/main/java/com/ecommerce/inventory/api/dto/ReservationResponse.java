package com.ecommerce.inventory.api.dto;

import com.ecommerce.inventory.domain.ReservationStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReservationResponse(
        UUID reservationId,
        UUID orderId,
        ReservationStatus status,
        Instant expiresAt,
        List<ReservationItemResponse> items,
        Instant createdAt
) {
    public record ReservationItemResponse(UUID productId, int quantity) {
    }
}
