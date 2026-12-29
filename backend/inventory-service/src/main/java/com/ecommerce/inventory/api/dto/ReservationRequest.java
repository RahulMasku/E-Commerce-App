package com.ecommerce.inventory.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReservationRequest(
        @NotNull(message = "Order ID is required")
        UUID orderId,

        Instant expiresAt,

        @NotEmpty(message = "Reservation items must not be empty")
        List<@Valid ReservationItemDto> items
) {
    public record ReservationItemDto(
            @NotNull(message = "Product ID is required")
            UUID productId,

            @Min(value = 1, message = "Quantity must be >= 1")
            int quantity
    ) {
    }
}
