package com.ecommerce.auth.api.dto;

import com.ecommerce.auth.domain.AccountStatus;

import java.util.List;
import java.util.UUID;

public record UserProfileResponse(
        UUID userId,
        String email,
        String fullName,
        AccountStatus status,
        List<String> roles
) {
}
