package com.ecommerce.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.gateway")
public record GatewayProperties(
        Cors cors,
        Jwt jwt,
        RateLimit rateLimit,
        Routes routes
) {
    public record Cors(String allowedOrigins) {}
    public record Jwt(String issuer, String jwksUri, long jwksCacheSeconds) {}
    public record RateLimit(boolean enabled, int requestsPerMinute) {}
    public record Routes(
            String authUrl,
            String customerUrl,
            String productUrl,
            String inventoryUrl,
            String cartUrl,
            String orderUrl,
            String notificationUrl,
            String deliveryUrl
    ) {}
}
