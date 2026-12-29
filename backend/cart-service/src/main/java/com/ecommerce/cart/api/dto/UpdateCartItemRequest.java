package com.ecommerce.cart.api.dto;

import jakarta.validation.constraints.Min;

public record UpdateCartItemRequest(
        @Min(value = 1, message = "Quantity must be >= 1")
        int quantity
) {
}
