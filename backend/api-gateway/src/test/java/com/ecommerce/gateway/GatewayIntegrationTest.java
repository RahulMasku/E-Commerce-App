package com.ecommerce.gateway;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class GatewayIntegrationTest {

    private static final String KEY_ID = "gw-test-kid";
    private static final String ISSUER = "ecommerce-auth-service";
    private static final RSAPublicKey PUBLIC_KEY;
    private static final RSAPrivateKey PRIVATE_KEY;
    private static final HttpServer MOCK_BACKEND;
    private static final String MOCK_BASE_URL;

    static {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair kp = gen.generateKeyPair();
            PUBLIC_KEY = (RSAPublicKey) kp.getPublic();
            PRIVATE_KEY = (RSAPrivateKey) kp.getPrivate();

            MOCK_BACKEND = HttpServer.create(new InetSocketAddress(0), 0);
            MOCK_BACKEND.createContext("/.well-known/jwks.json", ex -> {
                String n = base64UrlUnsigned(PUBLIC_KEY.getModulus());
                String e = base64UrlUnsigned(PUBLIC_KEY.getPublicExponent());
                String jwks = """
                        {"keys":[{"kty":"RSA","use":"sig","alg":"RS256","kid":"%s","n":"%s","e":"%s"}]}
                        """.formatted(KEY_ID, n, e);
                byte[] bytes = jwks.getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, bytes.length);
                ex.getResponseBody().write(bytes);
                ex.close();
            });
            MOCK_BACKEND.createContext("/api/v1/", ex -> {
                String userId = ex.getRequestHeaders().getFirst("X-User-Id");
                String roles = ex.getRequestHeaders().getFirst("X-User-Roles");
                String cid = ex.getRequestHeaders().getFirst("X-Correlation-Id");
                String body = """
                        {"path":"%s","method":"%s","userId":"%s","roles":"%s","cid":"%s"}
                        """.formatted(ex.getRequestURI().getPath(), ex.getRequestMethod(), userId, roles, cid);
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, bytes.length);
                ex.getResponseBody().write(bytes);
                ex.close();
            });
            MOCK_BACKEND.start();
            MOCK_BASE_URL = "http://localhost:" + MOCK_BACKEND.getAddress().getPort();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopMock() {
        MOCK_BACKEND.stop(0);
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.jwt.jwks-uri", () -> MOCK_BASE_URL + "/.well-known/jwks.json");
        registry.add("app.gateway.rate-limit.requests-per-minute", () -> "50");
        registry.add("app.gateway.routes.auth-url", () -> MOCK_BASE_URL);
        registry.add("app.gateway.routes.customer-url", () -> MOCK_BASE_URL);
        registry.add("app.gateway.routes.product-url", () -> MOCK_BASE_URL);
        registry.add("app.gateway.routes.inventory-url", () -> MOCK_BASE_URL);
        registry.add("app.gateway.routes.cart-url", () -> MOCK_BASE_URL);
        registry.add("app.gateway.routes.order-url", () -> MOCK_BASE_URL);
        registry.add("app.gateway.routes.notification-url", () -> MOCK_BASE_URL);
        registry.add("app.gateway.routes.delivery-url", () -> MOCK_BASE_URL);
    }

    @LocalServerPort
    private int port;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void publicRoutesWorkWithoutJwt() {
        assertThat(client().post().uri("/api/v1/auth/register").retrieve().toEntity(String.class).getBody())
                .contains("/api/v1/auth/register");
        assertThat(client().get().uri("/api/v1/products/123").retrieve().toEntity(String.class).getBody())
                .contains("/api/v1/products/123");
        assertThat(client().get().uri("/api/v1/categories").retrieve().toEntity(String.class).getBody())
                .contains("/api/v1/categories");
        assertThat(client().get().uri("/api/v1/inventory/123").retrieve().toEntity(String.class).getBody())
                .contains("/api/v1/inventory/123");
        assertThat(client().post().uri("/api/v1/delivery/quote").contentType(MediaType.APPLICATION_JSON)
                .body("{}").retrieve().toEntity(String.class).getBody())
                .contains("/api/v1/delivery/quote");
    }

    @Test
    void protectedRoutesRejectMissingInvalidAndExpiredJwt() {
        // Missing JWT
        assertThatThrownBy(() -> client().get().uri("/api/v1/orders").retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // Invalid JWT
        assertThatThrownBy(() -> client().get().uri("/api/v1/cart")
                .header("Authorization", "Bearer invalid.jwt.token")
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // Expired JWT
        String expired = signToken("cust-1", List.of("ROLE_CUSTOMER"), ISSUER, Instant.now().minusSeconds(60));
        assertThatThrownBy(() -> client().get().uri("/api/v1/customers/me")
                .header("Authorization", "Bearer " + expired)
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // Wrong issuer JWT
        String wrongIssuer = signToken("cust-1", List.of("ROLE_CUSTOMER"), "evil-issuer", Instant.now().plusSeconds(600));
        assertThatThrownBy(() -> client().get().uri("/api/v1/customers/me")
                .header("Authorization", "Bearer " + wrongIssuer)
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);
    }

    @Test
    void customerAndAdminRoleAuthorizationAndHeaderStripping() {
        String customerToken = signToken("cust-123", List.of("ROLE_CUSTOMER"), ISSUER, Instant.now().plusSeconds(600));
        String adminToken = signToken("admin-999", List.of("ROLE_ADMIN"), ISSUER, Instant.now().plusSeconds(600));

        // Customer route succeeds and strips spoofed X-User-Id
        var custRes = client().get().uri("/api/v1/customers/me")
                .header("Authorization", "Bearer " + customerToken)
                .header("X-User-Id", "spoofed-hacker-id")
                .retrieve().toEntity(String.class);
        assertThat(custRes.getStatusCode().value()).isEqualTo(200);
        assertThat(custRes.getBody()).contains("\"userId\":\"cust-123\"");
        assertThat(custRes.getBody()).doesNotContain("spoofed-hacker-id");

        // Customer accesses cart, orders, notifications, delivery shipments
        assertThat(client().get().uri("/api/v1/cart")
                .header("Authorization", "Bearer " + customerToken).retrieve().toEntity(String.class).getStatusCode().value())
                .isEqualTo(200);
        assertThat(client().get().uri("/api/v1/orders")
                .header("Authorization", "Bearer " + customerToken).retrieve().toEntity(String.class).getStatusCode().value())
                .isEqualTo(200);
        assertThat(client().get().uri("/api/v1/notifications/me")
                .header("Authorization", "Bearer " + customerToken).retrieve().toEntity(String.class).getStatusCode().value())
                .isEqualTo(200);
        assertThat(client().get().uri("/api/v1/delivery/shipments/order/1")
                .header("Authorization", "Bearer " + customerToken).retrieve().toEntity(String.class).getStatusCode().value())
                .isEqualTo(200);

        // Customer blocked (403) from ADMIN routes and internal routes
        assertThatThrownBy(() -> client().post().uri("/api/v1/products")
                .header("Authorization", "Bearer " + customerToken).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);
        assertThatThrownBy(() -> client().put().uri("/api/v1/inventory/1")
                .header("Authorization", "Bearer " + customerToken).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);
        assertThatThrownBy(() -> client().post().uri("/api/v1/inventory/reservations")
                .header("Authorization", "Bearer " + adminToken).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        // Admin succeeds (200) on ADMIN routes
        assertThat(client().post().uri("/api/v1/products")
                .header("Authorization", "Bearer " + adminToken).retrieve().toEntity(String.class).getStatusCode().value())
                .isEqualTo(200);
        assertThat(client().put().uri("/api/v1/inventory/1")
                .header("Authorization", "Bearer " + adminToken).retrieve().toEntity(String.class).getStatusCode().value())
                .isEqualTo(200);
        assertThat(client().patch().uri("/api/v1/orders/1/status")
                .header("Authorization", "Bearer " + adminToken).retrieve().toEntity(String.class).getStatusCode().value())
                .isEqualTo(200);
    }

    @Test
    void rateLimitingReturns429WhenLimitExceeded() {
        String ip = "10.99.99.99";
        boolean hit429 = false;
        for (int i = 0; i < 60; i++) {
            try {
                client().get().uri("/api/v1/products")
                        .header("X-Forwarded-For", ip)
                        .retrieve()
                        .toBodilessEntity();
            } catch (HttpClientErrorException.TooManyRequests ex) {
                hit429 = true;
                break;
            }
        }
        assertThat(hit429).isTrue();
    }

    private static String signToken(String subject, List<String> roles, String issuer, Instant exp) {
        return Jwts.builder()
                .header().keyId(KEY_ID).and()
                .issuer(issuer)
                .subject(subject)
                .claim("email", subject + "@example.com")
                .claim("roles", roles)
                .issuedAt(Date.from(Instant.now().minusSeconds(10)))
                .expiration(Date.from(exp))
                .signWith(PRIVATE_KEY, Jwts.SIG.RS256)
                .compact();
    }

    private static String base64UrlUnsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] stripped = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, stripped, 0, stripped.length);
            bytes = stripped;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
