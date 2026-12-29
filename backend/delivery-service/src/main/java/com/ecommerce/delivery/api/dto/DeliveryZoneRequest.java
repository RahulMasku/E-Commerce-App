package com.ecommerce.delivery.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeliveryZoneRequest(
        @NotBlank(message = "Zone name is required")
        @Size(max = 100)
        String name,

        @NotBlank(message = "Zone code is required")
        @Size(max = 40)
        String code,

        @NotBlank(message = "Country is required")
        @Size(max = 10)
        String country,

        boolean active
) {
}
