package com.ecommerce.gateway.security;

import com.ecommerce.gateway.config.GatewayProperties;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.LocatorAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigInteger;
import java.security.Key;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JwksKeyLocator extends LocatorAdapter<Key> {

    private static final Logger log = LoggerFactory.getLogger(JwksKeyLocator.class);

    private final GatewayProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Map<String, RSAPublicKey> cachedKeys = new ConcurrentHashMap<>();
    private volatile Instant lastFetchedAt = Instant.EPOCH;

    public JwksKeyLocator(GatewayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
    }

    @Override
    protected Key locate(JwsHeader header) {
        String kid = header.getKeyId();
        boolean unknownKid = kid != null && !cachedKeys.containsKey(kid);
        if (kid == null || isCacheExpired() || (unknownKid && Instant.now().isAfter(lastFetchedAt.plusSeconds(10)))) {
            refreshKeys();
        }
        if (kid != null) {
            return cachedKeys.get(kid);
        }
        return cachedKeys.values().stream().findFirst().orElse(null);
    }

    private boolean isCacheExpired() {
        long ttl = Math.max(10, properties.jwt().jwksCacheSeconds());
        return Instant.now().isAfter(lastFetchedAt.plusSeconds(ttl));
    }

    private synchronized void refreshKeys() {
        try {
            String body = restClient.get()
                    .uri(properties.jwt().jwksUri())
                    .retrieve()
                    .body(String.class);
            if (body == null) {
                return;
            }
            JsonNode root = objectMapper.readTree(body);
            JsonNode keysNode = root.get("keys");
            if (keysNode != null && keysNode.isArray()) {
                Map<String, RSAPublicKey> updated = new ConcurrentHashMap<>();
                for (JsonNode keyNode : keysNode) {
                    if ("RSA".equals(keyNode.path("kty").asText())) {
                        String kid = keyNode.path("kid").asText("default");
                        BigInteger modulus = new BigInteger(1, Base64.getUrlDecoder().decode(keyNode.path("n").asText()));
                        BigInteger exponent = new BigInteger(1, Base64.getUrlDecoder().decode(keyNode.path("e").asText()));
                        RSAPublicKey pub = (RSAPublicKey) KeyFactory.getInstance("RSA")
                                .generatePublic(new RSAPublicKeySpec(modulus, exponent));
                        updated.put(kid, pub);
                    }
                }
                if (!updated.isEmpty()) {
                    cachedKeys.clear();
                    cachedKeys.putAll(updated);
                    lastFetchedAt = Instant.now();
                    log.debug("Refreshed {} RSA public key(s) from JWKS {}", updated.size(), properties.jwt().jwksUri());
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to fetch JWKS from {}: {}", properties.jwt().jwksUri(), ex.getMessage());
        }
    }
}
