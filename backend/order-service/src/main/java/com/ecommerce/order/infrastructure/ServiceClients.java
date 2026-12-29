package com.ecommerce.order.infrastructure;

import com.ecommerce.order.common.exception.BusinessException;
import com.ecommerce.order.common.exception.ResourceNotFoundException;
import com.ecommerce.order.common.web.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Component
public class ServiceClients {

    private final RestClient customerClient;
    private final RestClient productClient;
    private final RestClient inventoryClient;
    private final RestClient cartClient;
    private final RestClient deliveryClient;
    private final String internalSecret;
    private final ObjectMapper objectMapper;

    public ServiceClients(
            @Value("${app.clients.customer-url}") String customerUrl,
            @Value("${app.clients.product-catalog-url}") String productUrl,
            @Value("${app.clients.inventory-url}") String inventoryUrl,
            @Value("${app.clients.cart-url}") String cartUrl,
            @Value("${app.clients.delivery-url}") String deliveryUrl,
            @Value("${app.security.internal-service-secret}") String internalSecret,
            ObjectMapper objectMapper) {
        this.customerClient = RestClient.builder().baseUrl(customerUrl).build();
        this.productClient = RestClient.builder().baseUrl(productUrl).build();
        this.inventoryClient = RestClient.builder().baseUrl(inventoryUrl).build();
        this.cartClient = RestClient.builder().baseUrl(cartUrl).build();
        this.deliveryClient = RestClient.builder().baseUrl(deliveryUrl).build();
        this.internalSecret = internalSecret;
        this.objectMapper = objectMapper;
    }

    public CustomerProfile getCustomer(UUID customerId) {
        try {
            String body = withHeaders(customerClient.get().uri("/api/v1/customers/{id}", customerId))
                    .retrieve().body(String.class);
            JsonNode d = objectMapper.readTree(body).get("data");
            return new CustomerProfile(
                    UUID.fromString(d.get("id").asText()),
                    d.path("email").asText(),
                    d.path("status").asText("ACTIVE")
            );
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Customer profile not found");
        } catch (Exception ex) {
            throw new BusinessException("Unable to validate customer", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public CustomerAddress getCustomerAddress(UUID customerId, UUID addressId) {
        try {
            String body = withHeaders(customerClient.get()
                    .uri("/api/v1/customers/{cid}/addresses/{aid}", customerId, addressId))
                    .retrieve().body(String.class);
            JsonNode d = objectMapper.readTree(body).get("data");
            return new CustomerAddress(
                    UUID.fromString(d.get("id").asText()),
                    d.path("fullName").asText(),
                    d.path("phoneNumber").asText(),
                    d.path("addressLine1").asText(),
                    d.path("city").asText(),
                    d.path("state").asText(),
                    d.path("country").asText("IN"),
                    d.path("postalCode").asText(),
                    body
            );
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Delivery address not found");
        } catch (Exception ex) {
            throw new BusinessException("Unable to validate delivery address", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public List<CartItem> getCartItems(UUID customerId) {
        try {
            String body = withHeaders(cartClient.get().uri("/api/v1/cart/internal/{cid}", customerId))
                    .retrieve().body(String.class);
            JsonNode itemsNode = objectMapper.readTree(body).get("data").get("items");
            List<CartItem> items = new ArrayList<>();
            if (itemsNode != null && itemsNode.isArray()) {
                for (JsonNode n : itemsNode) {
                    items.add(new CartItem(
                            UUID.fromString(n.get("productId").asText()),
                            n.path("quantity").asInt()
                    ));
                }
            }
            return items;
        } catch (Exception ex) {
            throw new BusinessException("Unable to retrieve customer cart", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public void clearCartBestEffort(UUID customerId) {
        try {
            withHeaders(cartClient.delete().uri("/api/v1/cart/internal/{cid}", customerId))
                    .retrieve().toBodilessEntity();
        } catch (Exception ignored) {
            // Best-effort clear after successful order creation
        }
    }

    public Map<UUID, ProductInfo> getProductsBatch(List<UUID> productIds) {
        try {
            String body = withHeaders(productClient.post().uri("/api/v1/products/batch")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("productIds", productIds)))
                    .retrieve().body(String.class);
            JsonNode data = objectMapper.readTree(body).get("data");
            Map<UUID, ProductInfo> map = new HashMap<>();
            if (data != null && data.isArray()) {
                for (JsonNode n : data) {
                    ProductInfo info = new ProductInfo(
                            UUID.fromString(n.get("id").asText()),
                            n.path("sku").asText(),
                            n.path("name").asText(),
                            new BigDecimal(n.path("price").asText("0")),
                            n.path("currency").asText("INR"),
                            n.path("active").asBoolean(false)
                    );
                    map.put(info.id(), info);
                }
            }
            return map;
        } catch (Exception ex) {
            throw new BusinessException("Unable to validate product catalog", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public DeliveryQuote getDeliveryQuote(String postalCode, String country, BigDecimal subtotal, String methodCode) {
        try {
            String body = withHeaders(deliveryClient.post().uri("/api/v1/delivery/quote")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "postalCode", postalCode,
                            "country", country,
                            "orderSubtotal", subtotal,
                            "deliveryMethodCode", methodCode
                    )))
                    .retrieve().body(String.class);
            JsonNode d = objectMapper.readTree(body).get("data");
            return new DeliveryQuote(
                    UUID.fromString(d.get("quoteId").asText()),
                    d.path("serviceable").asBoolean(false),
                    d.path("deliveryFee").isNull() ? BigDecimal.ZERO : new BigDecimal(d.path("deliveryFee").asText("0")),
                    d.path("deliveryMethodCode").asText(methodCode)
            );
        } catch (HttpClientErrorException.NotFound ex) {
            throw new BusinessException("Delivery method unavailable", HttpStatus.UNPROCESSABLE_ENTITY);
        } catch (Exception ex) {
            throw new BusinessException("Unable to calculate delivery quote", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public ReservationResult reserveInventory(UUID orderId, Instant expiresAt, List<CartItem> items) {
        try {
            List<Map<String, Object>> reqItems = items.stream()
                    .map(i -> Map.<String, Object>of("productId", i.productId(), "quantity", i.quantity()))
                    .toList();
            String body = withHeaders(inventoryClient.post().uri("/api/v1/inventory/reservations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "orderId", orderId,
                            "expiresAt", expiresAt,
                            "items", reqItems
                    )))
                    .retrieve().body(String.class);
            JsonNode d = objectMapper.readTree(body).get("data");
            return new ReservationResult(
                    UUID.fromString(d.get("reservationId").asText()),
                    Instant.parse(d.get("expiresAt").asText())
            );
        } catch (HttpClientErrorException.Conflict ex) {
            throw new BusinessException("Insufficient stock for one or more items", HttpStatus.CONFLICT);
        } catch (Exception ex) {
            throw new BusinessException("Inventory reservation failed", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public void releaseInventory(UUID orderId) {
        try {
            withHeaders(inventoryClient.post().uri("/api/v1/inventory/reservations/{id}/release", orderId))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // No reservation existed
        }
    }

    private <S extends RestClient.RequestHeadersSpec<?>> S withHeaders(S spec) {
        spec.header("X-Internal-Service-Token", internalSecret);
        String cid = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        if (cid != null) {
            spec.header(CorrelationIdFilter.CORRELATION_ID_HEADER, cid);
        }
        return spec;
    }

    public record CustomerProfile(UUID id, String email, String status) {}
    public record CustomerAddress(UUID id, String fullName, String phoneNumber, String line1,
                                  String city, String state, String country, String postalCode, String rawJson) {}
    public record CartItem(UUID productId, int quantity) {}
    public record ProductInfo(UUID id, String sku, String name, BigDecimal price, String currency, boolean active) {}
    public record DeliveryQuote(UUID quoteId, boolean serviceable, BigDecimal deliveryFee, String methodCode) {}
    public record ReservationResult(UUID reservationId, Instant expiresAt) {}
}
