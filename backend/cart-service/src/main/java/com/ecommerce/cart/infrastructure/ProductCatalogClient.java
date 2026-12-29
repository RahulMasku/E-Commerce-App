package com.ecommerce.cart.infrastructure;

import com.ecommerce.cart.common.exception.BusinessException;
import com.ecommerce.cart.common.exception.ResourceNotFoundException;
import com.ecommerce.cart.common.web.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.*;

@Component
public class ProductCatalogClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String internalSecret;

    public ProductCatalogClient(
            @Value("${app.clients.product-catalog-url}") String baseUrl,
            @Value("${app.security.internal-service-secret}") String internalSecret,
            ObjectMapper objectMapper) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.internalSecret = internalSecret;
        this.objectMapper = objectMapper;
    }

    public ProductSnapshot getActiveProduct(UUID productId) {
        try {
            var req = restClient.get().uri("/api/v1/products/{id}", productId);
            String cid = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
            if (cid != null) {
                req.header(CorrelationIdFilter.CORRELATION_ID_HEADER, cid);
            }
            String body = req.retrieve().body(String.class);
            JsonNode data = objectMapper.readTree(body).get("data");
            ProductSnapshot snapshot = parseSnapshot(data);
            if (!snapshot.active()) {
                throw new BusinessException("Product is inactive or unavailable", HttpStatus.CONFLICT);
            }
            return snapshot;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found: " + productId);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException("Unable to verify product details", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public Map<UUID, ProductSnapshot> getProductsBatch(List<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        try {
            var req = restClient.post()
                    .uri("/api/v1/products/batch")
                    .header("X-Internal-Service-Token", internalSecret)
                    .body(Map.of("productIds", productIds));
            String cid = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
            if (cid != null) {
                req.header(CorrelationIdFilter.CORRELATION_ID_HEADER, cid);
            }
            String body = req.retrieve().body(String.class);
            JsonNode data = objectMapper.readTree(body).get("data");
            Map<UUID, ProductSnapshot> map = new HashMap<>();
            if (data != null && data.isArray()) {
                for (JsonNode node : data) {
                    ProductSnapshot s = parseSnapshot(node);
                    map.put(s.id(), s);
                }
            }
            return map;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private ProductSnapshot parseSnapshot(JsonNode node) {
        return new ProductSnapshot(
                UUID.fromString(node.get("id").asText()),
                node.path("sku").asText(),
                node.path("name").asText(),
                new BigDecimal(node.path("price").asText("0")),
                node.path("currency").asText("INR"),
                node.path("imageUrl").isNull() ? null : node.path("imageUrl").asText(),
                node.path("active").asBoolean(true)
        );
    }

    public record ProductSnapshot(
            UUID id,
            String sku,
            String name,
            BigDecimal price,
            String currency,
            String imageUrl,
            boolean active
    ) {
    }
}
