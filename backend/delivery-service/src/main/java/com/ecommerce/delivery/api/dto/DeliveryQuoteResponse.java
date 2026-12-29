package com.ecommerce.delivery.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DeliveryQuoteResponse(
        UUID quoteId,
        boolean serviceable,
        String postalCode,
        String country,
        String deliveryMethodCode,
        String deliveryMethodName,
        BigDecimal deliveryFee,
        Integer estimatedMinDays,
        Integer estimatedMaxDays,
        Instant expiresAt
) {
}
