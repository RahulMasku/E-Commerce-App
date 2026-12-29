package com.ecommerce.inventory;

import com.ecommerce.inventory.api.dto.*;
import com.ecommerce.inventory.domain.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class InventoryIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OutboxEventRepository outboxRepository;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void inventoryCrudAtomicBatchIdempotentReserveReleaseAndAuditFlow() throws Exception {
        String adminId = UUID.randomUUID().toString();
        String custId = UUID.randomUUID().toString();
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();

        // 1. CUSTOMER cannot create inventory -> 403
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/inventory")
                .header("X-User-Id", custId)
                .header("X-User-Roles", "ROLE_CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateInventoryRequest(p1, 10, 3))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        // 2. ADMIN creates p1 (10) and p2 (2)
        client().post().uri("/api/v1/inventory")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateInventoryRequest(p1, 10, 3))
                .retrieve().toBodilessEntity();
        client().post().uri("/api/v1/inventory")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateInventoryRequest(p2, 2, 2))
                .retrieve().toBodilessEntity();

        // 3. Atomic batch rollback: p1=2 (ok), p2=5 (insufficient) -> 409 and p1 remains 0 reserved
        UUID failedOrder = UUID.randomUUID();
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/inventory/reservations")
                .header("X-Internal-Service-Token", "dev-internal-secret")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ReservationRequest(failedOrder, Instant.now().plusSeconds(900), List.of(
                        new ReservationRequest.ReservationItemDto(p1, 2),
                        new ReservationRequest.ReservationItemDto(p2, 5)
                )))
                .retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Conflict.class);

        JsonNode p1AfterFail = objectMapper.readTree(
                client().get().uri("/api/v1/inventory/" + p1).retrieve().toEntity(String.class).getBody()
        ).get("data");
        assertThat(p1AfterFail.get("reservedQuantity").asInt()).isEqualTo(0);
        assertThat(p1AfterFail.get("availableQuantity").asInt()).isEqualTo(10);

        // 4. Valid batch reservation + idempotent retry
        UUID okOrder = UUID.randomUUID();
        ReservationRequest okReq = new ReservationRequest(okOrder, Instant.now().plusSeconds(900), List.of(
                new ReservationRequest.ReservationItemDto(p1, 8),
                new ReservationRequest.ReservationItemDto(p2, 1)
        ));
        var res1 = client().post().uri("/api/v1/inventory/reservations")
                .header("X-Internal-Service-Token", "dev-internal-secret")
                .contentType(MediaType.APPLICATION_JSON).body(okReq)
                .retrieve().toEntity(String.class);
        assertThat(res1.getStatusCode().value()).isEqualTo(201);
        String resId1 = objectMapper.readTree(res1.getBody()).get("data").get("reservationId").asText();

        // Idempotent retry returns same reservationId without double-reserving
        var res2 = client().post().uri("/api/v1/inventory/reservations")
                .header("X-Internal-Service-Token", "dev-internal-secret")
                .contentType(MediaType.APPLICATION_JSON).body(okReq)
                .retrieve().toEntity(String.class);
        String resId2 = objectMapper.readTree(res2.getBody()).get("data").get("reservationId").asText();
        assertThat(resId2).isEqualTo(resId1);

        // Low-stock outbox event recorded (p1 available = 2 <= threshold 3)
        assertThat(outboxRepository.findAllByEventType("inventory.low_stock")).isNotEmpty();

        // 5. Idempotent release
        client().post().uri("/api/v1/inventory/reservations/" + okOrder + "/release")
                .header("X-Internal-Service-Token", "dev-internal-secret")
                .retrieve().toBodilessEntity();
        client().post().uri("/api/v1/inventory/reservations/" + okOrder + "/release")
                .header("X-Internal-Service-Token", "dev-internal-secret")
                .retrieve().toBodilessEntity();

        JsonNode p1AfterRelease = objectMapper.readTree(
                client().get().uri("/api/v1/inventory/" + p1).retrieve().toEntity(String.class).getBody()
        ).get("data");
        assertThat(p1AfterRelease.get("reservedQuantity").asInt()).isEqualTo(0);
        assertThat(p1AfterRelease.get("availableQuantity").asInt()).isEqualTo(10);

        // 6. Audit records exist
        var auditsRes = client().get().uri("/api/v1/inventory/" + p1 + "/audits")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .retrieve().toEntity(String.class);
        assertThat(objectMapper.readTree(auditsRes.getBody()).get("data").size()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void concurrentCustomersRacingForLastItemOnlyOneWins() throws Exception {
        String adminId = UUID.randomUUID().toString();
        UUID lastItemProduct = UUID.randomUUID();

        client().post().uri("/api/v1/inventory")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateInventoryRequest(lastItemProduct, 1, 1))
                .retrieve().toBodilessEntity();

        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger wins = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    client().post().uri("/api/v1/inventory/reservations")
                            .header("X-Internal-Service-Token", "dev-internal-secret")
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(new ReservationRequest(UUID.randomUUID(), Instant.now().plusSeconds(600),
                                    List.of(new ReservationRequest.ReservationItemDto(lastItemProduct, 1))))
                            .retrieve().toBodilessEntity();
                    wins.incrementAndGet();
                } catch (HttpClientErrorException.Conflict ex) {
                    conflicts.incrementAndGet();
                }
                return null;
            });
        }

        ready.await();
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(wins.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(1);

        JsonNode inv = objectMapper.readTree(
                client().get().uri("/api/v1/inventory/" + lastItemProduct).retrieve().toEntity(String.class).getBody()
        ).get("data");
        assertThat(inv.get("totalQuantity").asInt()).isEqualTo(1);
        assertThat(inv.get("reservedQuantity").asInt()).isEqualTo(1);
        assertThat(inv.get("availableQuantity").asInt()).isEqualTo(0);
    }
}
