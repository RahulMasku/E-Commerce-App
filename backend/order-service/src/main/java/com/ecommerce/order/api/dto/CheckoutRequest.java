package com.ecommerce.order.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CheckoutRequest(
        @NotNull(message = "Address ID is required")
        UUID addressId,

        @NotBlank(message = "Delivery method code is required")
        String deliveryMethodCode
) {
}
