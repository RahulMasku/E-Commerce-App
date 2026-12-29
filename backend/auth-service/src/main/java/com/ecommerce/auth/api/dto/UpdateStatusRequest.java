package com.ecommerce.auth.api.dto;

import com.ecommerce.auth.domain.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(
        @NotNull(message = "Account status is required")
        AccountStatus status
) {
}
