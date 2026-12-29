package com.ecommerce.customer.api.dto;

import com.ecommerce.customer.domain.CustomerStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateCustomerStatusRequest(
        @NotNull(message = "Status is required")
        CustomerStatus status
) {
}
