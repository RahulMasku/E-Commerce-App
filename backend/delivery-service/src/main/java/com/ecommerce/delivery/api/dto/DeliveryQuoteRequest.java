package com.ecommerce.delivery.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record DeliveryQuoteRequest(
        @NotBlank(message = "Postal code is required")
        String postalCode,

        @NotBlank(message = "Country is required")
        String country,

        @NotNull(message = "Order subtotal is required")
        @DecimalMin(value = "0.00", message = "Order subtotal must be >= 0")
        BigDecimal orderSubtotal,

        @NotBlank(message = "Delivery method code is required")
        String deliveryMethodCode
) {
}
