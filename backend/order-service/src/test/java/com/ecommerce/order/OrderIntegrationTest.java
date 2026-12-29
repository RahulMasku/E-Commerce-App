package com.ecommerce.order;

import com.ecommerce.order.api.dto.CancelOrderRequest;
import com.ecommerce.order.api.dto.CheckoutRequest;
import com.ecommerce.order.application.OrderExpiryScheduler;
import com.ecommerce.order.application.OrderPersistenceService;
import com.ecommerce.order.application.OrderService;
import com.ecommerce.order.domain.Order;
import com.ecommerce.order.domain.OrderRepository;
import com.ecommerce.order.domain.OrderStatus;
import com.ecommerce.order.infrastructure.OutboxPublisher;
import com.ecommerce.order.infrastructure.RabbitMqConfig;
import com.ecommerce.order.infrastructure.ServiceClients;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class OrderIntegrationTest {

    private static final UUID PRODUCT_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID VALID_ADDRESS_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID INVALID_ADDRESS_ID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    private static final AtomicBoolean CART_EMPTY = new AtomicBoolean(false);
    private static final AtomicBoolean CART_CLEARED = new AtomicBoolean(false);
    private static final AtomicBoolean PRODUCT_ACTIVE = new AtomicBoolean(true);
    private static final AtomicReference<String> PRODUCT_PRICE = new AtomicReference<>("1000.00");
    private static final AtomicBoolean DELIVERY_SERVICEABLE = new AtomicBoolean(true);
    private static final AtomicBoolean INVENTORY_SUFFICIENT = new AtomicBoolean(true);
    private static final AtomicInteger RELEASE_CALL_COUNT = new AtomicInteger(0);

    private static final HttpServer MOCK_SERVICES;
    private static final String MOCK_BASE_URL;

    static {
        try {
            MOCK_SERVICES = HttpServer.create(new InetSocketAddress(0), 0);
            MOCK_SERVICES.createContext("/api/v1/customers/", ex -> {
                String path = ex.getRequestURI().getPath();
                if (path.endsWith(INVALID_ADDRESS_ID.toString())) {
                    ex.sendResponseHeaders(404, -1);
                } else if (path.contains("/addresses/")) {
                    respond(ex, 200, """
                            {"success":true,"data":{"id":"%s","fullName":"Alice","phoneNumber":"+919876543210","addressLine1":"MG Road","city":"Bengaluru","state":"KA","country":"IN","postalCode":"560001"}}
                            """.formatted(VALID_ADDRESS_ID));
                } else {
                    respond(ex, 200, """
                            {"success":true,"data":{"id":"%s","email":"alice@example.com","status":"ACTIVE"}}
                            """.formatted(UUID.randomUUID()));
                }
                ex.close();
            });
            MOCK_SERVICES.createContext("/api/v1/cart/internal/", ex -> {
                if ("DELETE".equals(ex.getRequestMethod())) {
                    CART_CLEARED.set(true);
                    respond(ex, 200, "{\"success\":true}");
                } else if (CART_EMPTY.get()) {
                    respond(ex, 200, "{\"success\":true,\"data\":{\"items\":[]}}");
                } else {
                    respond(ex, 200, """
                            {"success":true,"data":{"items":[{"productId":"%s","quantity":2}]}}
                            """.formatted(PRODUCT_ID));
                }
                ex.close();
            });
            MOCK_SERVICES.createContext("/api/v1/products/batch", ex -> {
                respond(ex, 200, """
                        {"success":true,"data":[{"id":"%s","sku":"SKU-1","name":"Mechanical Keyboard","price":%s,"currency":"INR","active":%s}]}
                        """.formatted(PRODUCT_ID, PRODUCT_PRICE.get(), PRODUCT_ACTIVE.get()));
                ex.close();
            });
            MOCK_SERVICES.createContext("/api/v1/delivery/quote", ex -> {
                respond(ex, 200, """
                        {"success":true,"data":{"quoteId":"%s","serviceable":%s,"deliveryFee":50.00,"deliveryMethodCode":"STANDARD"}}
                        """.formatted(UUID.randomUUID(), DELIVERY_SERVICEABLE.get()));
                ex.close();
            });
            MOCK_SERVICES.createContext("/api/v1/inventory/reservations", ex -> {
                String path = ex.getRequestURI().getPath();
                if (path.endsWith("/release")) {
                    RELEASE_CALL_COUNT.incrementAndGet();
                    respond(ex, 200, "{\"success\":true}");
                } else if (!INVENTORY_SUFFICIENT.get()) {
                    respond(ex, 409, "{\"success\":false,\"message\":\"Out of stock\"}");
                } else {
                    respond(ex, 201, """
                            {"success":true,"data":{"reservationId":"%s","expiresAt":"%s"}}
                            """.formatted(UUID.randomUUID(), Instant.now().plusSeconds(900)));
                }
                ex.close();
            });
            MOCK_SERVICES.start();
            MOCK_BASE_URL = "http://localhost:" + MOCK_SERVICES.getAddress().getPort();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange ex, int status, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
    }

    @AfterAll
    static void stopMock() {
        MOCK_SERVICES.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("app.clients.customer-url", () -> MOCK_BASE_URL);
        registry.add("app.clients.product-catalog-url", () -> MOCK_BASE_URL);
        registry.add("app.clients.inventory-url", () -> MOCK_BASE_URL);
        registry.add("app.clients.cart-url", () -> MOCK_BASE_URL);
        registry.add("app.clients.delivery-url", () -> MOCK_BASE_URL);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private OutboxPublisher outboxPublisher;
    @Autowired
    private OrderExpiryScheduler expiryScheduler;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ServiceClients serviceClients;

    @BeforeEach
    void resetFlags() {
        CART_EMPTY.set(false);
        CART_CLEARED.set(false);
        PRODUCT_ACTIVE.set(true);
        PRODUCT_PRICE.set("1000.00");
        DELIVERY_SERVICEABLE.set(true);
        INVENTORY_SUFFICIENT.set(true);
        RELEASE_CALL_COUNT.set(0);
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void successfulCheckoutAuthoritativePriceIdempotencyHistoryAndRabbitMq() throws Exception {
        // Bind a test queue to ecommerce.events for order.*
        RabbitAdmin admin = new RabbitAdmin(rabbitTemplate);
        org.springframework.amqp.core.Queue testQueue = QueueBuilder.durable("test.order.events.q").build();
        admin.declareQueue(testQueue);
        admin.declareBinding(BindingBuilder.bind(testQueue)
                .to(new TopicExchange(RabbitMqConfig.EXCHANGE_NAME, true, false))
                .with("order.*"));

        UUID customerId = UUID.randomUUID();
        String idemKey = "idem-" + UUID.randomUUID();
        PRODUCT_PRICE.set("1250.00"); // Changed product price -> authoritative 1250 * 2 + 50 = 2550

        // 1. Successful checkout
        var res = client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", idemKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toEntity(String.class);
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        JsonNode data = objectMapper.readTree(res.getBody()).get("data");
        UUID orderId = UUID.fromString(data.get("orderId").asText());
        String orderNumber = data.get("orderNumber").asText();
        assertThat(data.get("status").asText()).isEqualTo("PENDING_PAYMENT");
        assertThat(data.get("subtotalAmount").decimalValue()).isEqualByComparingTo("2500.00");
        assertThat(data.get("deliveryFee").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(data.get("totalAmount").decimalValue()).isEqualByComparingTo("2550.00");
        assertThat(data.get("items").get(0).get("sku").asText()).isEqualTo("SKU-1");
        assertThat(data.get("history").size()).isEqualTo(2);
        assertThat(CART_CLEARED.get()).isTrue();

        // 2. Duplicate checkout request with same Idempotency-Key returns same order
        var dupRes = client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", idemKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toEntity(String.class);
        assertThat(objectMapper.readTree(dupRes.getBody()).get("data").get("orderId").asText())
                .isEqualTo(orderId.toString());

        // 3. Order history endpoints
        var listRes = client().get().uri("/api/v1/orders")
                .header("X-User-Id", customerId.toString()).retrieve().toEntity(String.class);
        assertThat(listRes.getBody()).contains(orderNumber);

        var byNumRes = client().get().uri("/api/v1/orders/number/" + orderNumber)
                .header("X-User-Id", customerId.toString()).retrieve().toEntity(String.class);
        assertThat(byNumRes.getBody()).contains(orderId.toString());

        // 4. Outbox publishes order.created to RabbitMQ
        outboxPublisher.publishPendingEvents();
        Object msg = rabbitTemplate.receiveAndConvert("test.order.events.q", 5000);
        assertThat(msg).isNotNull();
        assertThat(msg.toString()).contains(orderNumber).contains("PENDING_PAYMENT");

        // 5. Idempotent customer cancellation releases stock and publishes order.cancelled
        var cancel1 = client().post().uri("/api/v1/orders/" + orderId + "/cancel")
                .header("X-User-Id", customerId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CancelOrderRequest("Changed mind"))
                .retrieve().toEntity(String.class);
        assertThat(objectMapper.readTree(cancel1.getBody()).get("data").get("status").asText()).isEqualTo("CANCELLED");
        assertThat(RELEASE_CALL_COUNT.get()).isEqualTo(1);

        // Second cancel is idempotent (no duplicate release)
        var cancel2 = client().post().uri("/api/v1/orders/" + orderId + "/cancel")
                .header("X-User-Id", customerId.toString())
                .retrieve().toEntity(String.class);
        assertThat(objectMapper.readTree(cancel2.getBody()).get("data").get("status").asText()).isEqualTo("CANCELLED");
        assertThat(RELEASE_CALL_COUNT.get()).isEqualTo(1);
    }

    @Test
    void validationFailuresOutOfStockAndConcurrentCheckout() throws Exception {
        UUID customerId = UUID.randomUUID();

        // Empty cart -> 400
        CART_EMPTY.set(true);
        assertThatThrownBy(() -> client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.BadRequest.class);
        CART_EMPTY.set(false);

        // Invalid address -> 404
        assertThatThrownBy(() -> client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(INVALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.NotFound.class);

        // Inactive product -> 409
        PRODUCT_ACTIVE.set(false);
        assertThatThrownBy(() -> client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Conflict.class);
        PRODUCT_ACTIVE.set(true);

        // Delivery unavailable -> 422
        DELIVERY_SERVICEABLE.set(false);
        assertThatThrownBy(() -> client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.UnprocessableContent.class);
        DELIVERY_SERVICEABLE.set(true);

        // Insufficient stock -> 409 and order saved as OUT_OF_STOCK
        INVENTORY_SUFFICIENT.set(false);
        String oosKey = "oos-" + UUID.randomUUID();
        assertThatThrownBy(() -> client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", oosKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Conflict.class);
        assertThat(orderRepository.findByIdempotencyKey(oosKey).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.OUT_OF_STOCK);
        INVENTORY_SUFFICIENT.set(true);

        // Concurrent checkout with same Idempotency-Key -> only 1 order created
        String concKey = "conc-" + UUID.randomUUID();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                var r = client().post().uri("/api/v1/orders/checkout")
                        .header("X-User-Id", customerId.toString())
                        .header("Idempotency-Key", concKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                        .retrieve().toEntity(String.class);
                return objectMapper.readTree(r.getBody()).get("data").get("orderId").asText();
            }));
        }
        start.countDown();
        String id1 = futures.get(0).get(15, TimeUnit.SECONDS);
        String id2 = futures.get(1).get(15, TimeUnit.SECONDS);
        pool.shutdown();
        assertThat(id1).isEqualTo(id2);
    }

    @Test
    void unpaidOrderExpiryAndRestartRecoveryAndSagaCompensation() throws Exception {
        UUID customerId = UUID.randomUUID();

        // Create an order and simulate expiry (backdate payment_expires_at)
        var res = client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", "exp-" + UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toEntity(String.class);
        UUID expOrderId = UUID.fromString(objectMapper.readTree(res.getBody()).get("data").get("orderId").asText());

        jdbcTemplate.update("UPDATE orders SET payment_expires_at = NOW() - INTERVAL '1 minute' WHERE id = ?", expOrderId);

        // Also insert/simulate a stuck PENDING_INVENTORY order from before a restart
        var res2 = client().post().uri("/api/v1/orders/checkout")
                .header("X-User-Id", customerId.toString())
                .header("Idempotency-Key", "stuck-" + UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD"))
                .retrieve().toEntity(String.class);
        UUID stuckOrderId = UUID.fromString(objectMapper.readTree(res2.getBody()).get("data").get("orderId").asText());
        jdbcTemplate.update("UPDATE orders SET status = 'PENDING_INVENTORY', created_at = NOW() - INTERVAL '5 minutes' WHERE id = ?", stuckOrderId);

        expiryScheduler.processExpiredOrders();

        assertThat(orderRepository.findById(expOrderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.EXPIRED);
        assertThat(orderRepository.findById(stuckOrderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.EXPIRED);
        assertThat(RELEASE_CALL_COUNT.get()).isGreaterThanOrEqualTo(2);

        // Saga compensation unit check: if persistence fails after reservation, releaseInventory is called
        OrderPersistenceService failingPersistence = mock(OrderPersistenceService.class);
        ServiceClients mockClients = mock(ServiceClients.class);
        OrderRepository mockRepo = mock(OrderRepository.class);
        OrderService sagaService = new OrderService(mockRepo, failingPersistence, mockClients, 900);

        UUID cid = UUID.randomUUID();
        when(mockRepo.findByIdempotencyKey("comp-1")).thenReturn(Optional.empty());
        when(mockClients.getCustomer(cid)).thenReturn(new ServiceClients.CustomerProfile(cid, "a@b.com", "ACTIVE"));
        when(mockClients.getCustomerAddress(cid, VALID_ADDRESS_ID)).thenReturn(
                new ServiceClients.CustomerAddress(VALID_ADDRESS_ID, "A", "+919876543210", "L1", "BLR", "KA", "IN", "560001", "{}"));
        when(mockClients.getCartItems(cid)).thenReturn(List.of(new ServiceClients.CartItem(PRODUCT_ID, 1)));
        when(mockClients.getProductsBatch(any())).thenReturn(Map.of(PRODUCT_ID,
                new ServiceClients.ProductInfo(PRODUCT_ID, "SKU", "Item", new BigDecimal("100.00"), "INR", true)));
        when(mockClients.getDeliveryQuote(any(), any(), any(), any())).thenReturn(
                new ServiceClients.DeliveryQuote(UUID.randomUUID(), true, BigDecimal.ZERO, "STANDARD"));
        Order pendingOrder = new Order(UUID.randomUUID(), "ORD-1", cid, "comp-1", "hash",
                OrderStatus.PENDING_INVENTORY, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN,
                "INR", "STANDARD", UUID.randomUUID(), "{}", Instant.now().plusSeconds(900));
        when(failingPersistence.createPendingInventoryOrder(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(pendingOrder);
        when(mockClients.reserveInventory(any(), any(), any()))
                .thenReturn(new ServiceClients.ReservationResult(UUID.randomUUID(), Instant.now().plusSeconds(900)));
        when(failingPersistence.completeCheckoutToPendingPayment(any(), any(), any()))
                .thenThrow(new RuntimeException("Simulated DB failure after reservation"));

        assertThatThrownBy(() -> sagaService.checkout(cid, "comp-1", new CheckoutRequest(VALID_ADDRESS_ID, "STANDARD")))
                .isInstanceOf(RuntimeException.class);
        verify(mockClients).releaseInventory(pendingOrder.getId());
    }
}
