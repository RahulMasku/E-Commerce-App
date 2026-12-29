package com.ecommerce.customer.api.dto;

import com.ecommerce.customer.domain.CustomerStatus;

import java.time.Instant;
import java.util.UUID;

public record CustomerResponse(
        UUID id,
        String email,
        String fullName,
        String phoneNumber,
        CustomerStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
