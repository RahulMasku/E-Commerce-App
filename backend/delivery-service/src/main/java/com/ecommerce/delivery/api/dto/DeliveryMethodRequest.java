package com.ecommerce.delivery.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeliveryMethodRequest(
        @NotBlank(message = "Method code is required")
        @Size(max = 40)
        String code,

        @NotBlank(message = "Display name is required")
        @Size(max = 100)
        String displayName,

        @Min(0)
        int estimatedMinDays,

        @Min(0)
        int estimatedMaxDays,

        boolean active
) {
}
