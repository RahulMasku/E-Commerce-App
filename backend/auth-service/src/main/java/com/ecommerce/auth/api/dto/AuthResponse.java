package com.ecommerce.auth.api.dto;

import java.util.List;
import java.util.UUID;

public record AuthResponse(
        UUID userId,
        String email,
        String fullName,
        List<String> roles,
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds
) {
}
