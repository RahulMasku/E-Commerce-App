package com.ecommerce.cart;

import com.ecommerce.cart.api.dto.AddCartItemRequest;
import com.ecommerce.cart.api.dto.UpdateCartItemRequest;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class CartIntegrationTest {

    private static final UUID ACTIVE_PRODUCT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID INACTIVE_PRODUCT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final AtomicReference<String> ACTIVE_PRICE = new AtomicReference<>("1000.00");
    private static final AtomicBoolean PRODUCT_ACTIVE = new AtomicBoolean(true);

    private static final HttpServer MOCK_CATALOG;
    private static final String MOCK_CATALOG_URL;

    static {
        try {
            MOCK_CATALOG = HttpServer.create(new InetSocketAddress(0), 0);
            MOCK_CATALOG.createContext("/api/v1/products/batch", ex -> {
                String json = """
                        {"success":true,"data":[{"id":"%s","sku":"SKU-1","name":"Laptop Stand","price":%s,"currency":"INR","imageUrl":null,"active":%s}]}
                        """.formatted(ACTIVE_PRODUCT_ID, ACTIVE_PRICE.get(), PRODUCT_ACTIVE.get());
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, bytes.length);
                ex.getResponseBody().write(bytes);
                ex.close();
            });
            MOCK_CATALOG.createContext("/api/v1/products/", ex -> {
                String path = ex.getRequestURI().getPath();
                if (path.endsWith(ACTIVE_PRODUCT_ID.toString())) {
                    String json = """
                            {"success":true,"data":{"id":"%s","sku":"SKU-1","name":"Laptop Stand","price":%s,"currency":"INR","imageUrl":null,"active":%s}}
                            """.formatted(ACTIVE_PRODUCT_ID, ACTIVE_PRICE.get(), PRODUCT_ACTIVE.get());
                    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                    ex.getResponseHeaders().add("Content-Type", "application/json");
                    ex.sendResponseHeaders(200, bytes.length);
                    ex.getResponseBody().write(bytes);
                } else if (path.endsWith(INACTIVE_PRODUCT_ID.toString())) {
                    String json = """
                            {"success":true,"data":{"id":"%s","sku":"SKU-2","name":"Old Item","price":500.00,"currency":"INR","imageUrl":null,"active":false}}
                            """.formatted(INACTIVE_PRODUCT_ID);
                    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                    ex.getResponseHeaders().add("Content-Type", "application/json");
                    ex.sendResponseHeaders(200, bytes.length);
                    ex.getResponseBody().write(bytes);
                } else {
                    ex.sendResponseHeaders(404, -1);
                }
                ex.close();
            });
            MOCK_CATALOG.start();
            MOCK_CATALOG_URL = "http://localhost:" + MOCK_CATALOG.getAddress().getPort();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopMock() {
        MOCK_CATALOG.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("app.clients.product-catalog-url", () -> MOCK_CATALOG_URL);
        registry.add("app.cart.ttl-seconds", () -> "2");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void cartLifecycleAuthoritativePricingAndRedisExpiry() throws Exception {
        UUID customerId = UUID.randomUUID();
        ACTIVE_PRICE.set("1000.00");
        PRODUCT_ACTIVE.set(true);

        // 1. Add active product
        var addRes = client().post()
                .uri("/api/v1/cart/items")
                .header("X-User-Id", customerId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AddCartItemRequest(ACTIVE_PRODUCT_ID, 2))
                .retrieve()
                .toEntity(String.class);
        assertThat(addRes.getStatusCode().value()).isEqualTo(200);
        JsonNode data1 = objectMapper.readTree(addRes.getBody()).get("data");
        assertThat(data1.get("subtotal").decimalValue()).isEqualByComparingTo("2000.00");
        assertThat(data1.get("totalQuantity").asInt()).isEqualTo(2);

        // 2. Inactive product rejected -> 409 Conflict
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/cart/items")
                .header("X-User-Id", customerId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AddCartItemRequest(INACTIVE_PRODUCT_ID, 1))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Conflict.class);

        // 3. Negative quantity -> 400 Bad Request
        assertThatThrownBy(() -> client().put()
                .uri("/api/v1/cart/items/" + ACTIVE_PRODUCT_ID)
                .header("X-User-Id", customerId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateCartItemRequest(0))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.BadRequest.class);

        // 4. Update quantity to 3 and verify authoritative price recalculation when catalog price changes
        client().put()
                .uri("/api/v1/cart/items/" + ACTIVE_PRODUCT_ID)
                .header("X-User-Id", customerId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateCartItemRequest(3))
                .retrieve()
                .toBodilessEntity();

        ACTIVE_PRICE.set("1200.00");
        var getRes = client().get()
                .uri("/api/v1/cart")
                .header("X-User-Id", customerId.toString())
                .retrieve()
                .toEntity(String.class);
        JsonNode data2 = objectMapper.readTree(getRes.getBody()).get("data");
        assertThat(data2.get("subtotal").decimalValue()).isEqualByComparingTo("3600.00");

        // 5. Internal cart endpoint: CUSTOMER gets 403, INTERNAL gets 200
        assertThatThrownBy(() -> client().get()
                .uri("/api/v1/cart/internal/" + customerId)
                .header("X-User-Id", customerId.toString())
                .header("X-User-Roles", "ROLE_CUSTOMER")
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        var internalRes = client().get()
                .uri("/api/v1/cart/internal/" + customerId)
                .header("X-Internal-Service-Token", "dev-internal-secret")
                .retrieve()
                .toEntity(String.class);
        assertThat(internalRes.getStatusCode().value()).isEqualTo(200);
        assertThat(objectMapper.readTree(internalRes.getBody()).get("data").get("subtotal").decimalValue())
                .isEqualByComparingTo("3600.00");

        // 6. Verify Redis persistence and TTL expiration (2s configured)
        String redisKey = "cart:" + customerId;
        assertThat(redisTemplate.hasKey(redisKey)).isTrue();
        Thread.sleep(2500);
        assertThat(redisTemplate.hasKey(redisKey)).isFalse();

        // 7. Re-add and clear cart
        client().post().uri("/api/v1/cart/items")
                .header("X-User-Id", customerId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AddCartItemRequest(ACTIVE_PRODUCT_ID, 1))
                .retrieve().toBodilessEntity();
        client().delete().uri("/api/v1/cart")
                .header("X-User-Id", customerId.toString())
                .retrieve().toBodilessEntity();
        assertThat(redisTemplate.hasKey(redisKey)).isFalse();
    }
}
