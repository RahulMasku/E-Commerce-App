package com.ecommerce.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String issuer,
        String keyId,
        long accessExpirationSeconds,
        long refreshExpirationSeconds,
        String rsaPrivateKey,
        String rsaPublicKey
) {
}
