package com.ecommerce.notification;

import com.ecommerce.notification.domain.NotificationRepository;
import com.ecommerce.notification.domain.ProcessedEventRepository;
import com.ecommerce.notification.infrastructure.RabbitMqConfig;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class NotificationIntegrationTest {

    private static final UUID FAILING_CUSTOMER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final HttpServer MOCK_CUSTOMER;
    private static final String MOCK_CUSTOMER_URL;

    static {
        try {
            MOCK_CUSTOMER = HttpServer.create(new InetSocketAddress(0), 0);
            MOCK_CUSTOMER.createContext("/api/v1/customers/", ex -> {
                String path = ex.getRequestURI().getPath();
                if (path.endsWith(FAILING_CUSTOMER_ID.toString())) {
                    ex.sendResponseHeaders(500, -1);
                } else {
                    String json = """
                            {"success":true,"data":{"id":"11111111-1111-1111-1111-111111111111","email":"buyer@example.com","fullName":"Alice Buyer"}}
                            """;
                    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                    ex.getResponseHeaders().add("Content-Type", "application/json");
                    ex.sendResponseHeaders(200, bytes.length);
                    ex.getResponseBody().write(bytes);
                }
                ex.close();
            });
            MOCK_CUSTOMER.start();
            MOCK_CUSTOMER_URL = "http://localhost:" + MOCK_CUSTOMER.getAddress().getPort();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopMock() {
        MOCK_CUSTOMER.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("app.clients.customer-url", () -> MOCK_CUSTOMER_URL);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private ProcessedEventRepository processedEventRepository;
    @Autowired
    private GenericContainer<?> mailpitContainer;
    @Autowired
    private ObjectMapper objectMapper;

    private String mailpitBaseUrl() {
        return "http://" + mailpitContainer.getHost() + ":" + mailpitContainer.getMappedPort(8025);
    }

    @Test
    void consumesAllEventsSendsHtmlEmailsToMailpitDeduplicatesAndRoutesFailuresToDlq() throws Exception {
        UUID customerId = UUID.randomUUID();
        String orderId = UUID.randomUUID().toString();
        String orderCreatedEventId = "evt-" + UUID.randomUUID();

        // 1. customer.registered
        rabbitTemplate.convertAndSend(RabbitMqConfig.EVENTS_EXCHANGE, "customer.registered", """
                {"eventId":"reg-%s","customerId":"%s","recipientEmail":"alice@example.com","fullName":"Alice"}
                """.formatted(customerId, customerId));

        // 2. order.created (without recipientEmail -> fetches buyer@example.com from Customer Service!)
        String orderCreatedPayload = """
                {
                  "eventId":"%s",
                  "orderId":"%s",
                  "orderNumber":"ORD-TEST-1001",
                  "customerId":"%s",
                  "status":"PENDING_PAYMENT",
                  "subtotalAmount":"2000.00",
                  "deliveryFee":"50.00",
                  "totalAmount":"2050.00",
                  "currency":"INR",
                  "items":[
                    {"productName":"Mechanical Keyboard","quantity":2,"unitPrice":"1000.00","lineTotal":"2000.00"}
                  ]
                }
                """.formatted(orderCreatedEventId, orderId, customerId);
        rabbitTemplate.convertAndSend(RabbitMqConfig.EVENTS_EXCHANGE, "order.created", orderCreatedPayload);

        // 3. Duplicate order.created with same eventId -> must NOT send duplicate email
        rabbitTemplate.convertAndSend(RabbitMqConfig.EVENTS_EXCHANGE, "order.created", orderCreatedPayload);

        // 4. order.cancelled & order.expired
        rabbitTemplate.convertAndSend(RabbitMqConfig.EVENTS_EXCHANGE, "order.cancelled", """
                {"eventId":"can-%s","orderId":"%s","orderNumber":"ORD-TEST-1001","customerId":"%s","recipientEmail":"buyer@example.com","reason":"Customer cancelled"}
                """.formatted(orderId, orderId, customerId));
        rabbitTemplate.convertAndSend(RabbitMqConfig.EVENTS_EXCHANGE, "order.expired", """
                {"eventId":"exp-%s","orderId":"%s","orderNumber":"ORD-TEST-1001","customerId":"%s","recipientEmail":"buyer@example.com"}
                """.formatted(orderId, orderId, customerId));

        // Wait for async RabbitMQ consumers
        long deadline = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < deadline && processedEventRepository.count() < 4) {
            Thread.sleep(200);
        }
        assertThat(processedEventRepository.count()).isEqualTo(4);

        // Verify Mailpit received exactly 4 emails (no duplicate for repeated order.created!)
        RestClient mailpit = RestClient.create(mailpitBaseUrl());
        String messagesJson = mailpit.get().uri("/api/v1/messages").retrieve().body(String.class);
        JsonNode messagesRoot = objectMapper.readTree(messagesJson);
        assertThat(messagesRoot.get("total").asInt()).isEqualTo(4);

        // Verify order.created email HTML contains order number, item, quantity, subtotal, delivery fee, total, status
        boolean foundOrderEmail = false;
        for (JsonNode m : messagesRoot.get("messages")) {
            if (m.get("Subject").asText().contains("ORD-TEST-1001 (PENDING_PAYMENT)")) {
                String msgId = m.get("ID").asText();
                String detail = mailpit.get().uri("/api/v1/message/" + msgId).retrieve().body(String.class);
                assertThat(detail)
                        .contains("ORD-TEST-1001")
                        .contains("Mechanical Keyboard")
                        .contains("2000.00")
                        .contains("50.00")
                        .contains("2050.00")
                        .contains("PENDING_PAYMENT");
                foundOrderEmail = true;
            }
        }
        assertThat(foundOrderEmail).isTrue();

        // 5. Verify notification history API for customer
        RestClient api = RestClient.create("http://localhost:" + port);
        String historyJson = api.get().uri("/api/v1/notifications/me")
                .header("X-User-Id", customerId.toString())
                .retrieve().body(String.class);
        JsonNode content = objectMapper.readTree(historyJson).get("data").get("content");
        assertThat(content.size()).isEqualTo(4);

        String firstNotifId = content.get(0).get("id").asText();
        String readRes = api.patch().uri("/api/v1/notifications/" + firstNotifId + "/read")
                .header("X-User-Id", customerId.toString())
                .retrieve().body(String.class);
        assertThat(readRes).contains("\"isRead\":true");

        // 6. Failure -> retries 3 times then routes to DLQ
        rabbitTemplate.convertAndSend(RabbitMqConfig.EVENTS_EXCHANGE, "order.created", """
                {"eventId":"fail-%s","orderId":"%s","orderNumber":"ORD-FAIL","customerId":"%s"}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), FAILING_CUSTOMER_ID));

        Object dlqMsg = rabbitTemplate.receiveAndConvert(RabbitMqConfig.NOTIFICATION_DLQ, 10000);
        assertThat(dlqMsg).isNotNull();
        assertThat(dlqMsg.toString()).contains("ORD-FAIL");
    }
}
