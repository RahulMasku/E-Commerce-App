package com.ecommerce.customer.api.dto;

import com.ecommerce.customer.domain.AddressType;

import java.time.Instant;
import java.util.UUID;

public record AddressResponse(
        UUID id,
        UUID customerId,
        String fullName,
        String phoneNumber,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String country,
        String postalCode,
        AddressType addressType,
        boolean isDefault,
        Instant createdAt,
        Instant updatedAt
) {
}
