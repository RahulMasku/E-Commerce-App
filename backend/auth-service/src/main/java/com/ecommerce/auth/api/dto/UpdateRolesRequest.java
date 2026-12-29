package com.ecommerce.auth.api.dto;

import com.ecommerce.auth.domain.RoleName;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UpdateRolesRequest(
        @NotEmpty(message = "At least one role is required")
        Set<RoleName> roles
) {
}
