package com.ecommerce.delivery.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PostalCodeRequest(
        @NotNull(message = "Zone ID is required")
        UUID zoneId,

        @NotBlank(message = "Postal code is required")
        @Size(max = 20)
        String postalCode,

        @NotBlank(message = "Country is required")
        @Size(max = 10)
        String country,

        boolean active
) {
}
