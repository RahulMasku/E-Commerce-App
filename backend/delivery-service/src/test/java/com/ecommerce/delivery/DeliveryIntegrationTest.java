package com.ecommerce.delivery;

import com.ecommerce.delivery.api.dto.*;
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

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class DeliveryIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void serviceableAndNonServiceablePostalCodesAndFreeThresholdFlow() throws Exception {
        String adminId = UUID.randomUUID().toString();
        String custId = UUID.randomUUID().toString();

        // 1. CUSTOMER cannot create delivery zone -> 403
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/delivery/zones")
                .header("X-User-Id", custId)
                .header("X-User-Roles", "ROLE_CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryZoneRequest("Zone A", "ZONE-A", "IN", true))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        // 2. ADMIN configures zone, postal code, method, and fee rule (with free threshold 1000)
        var zoneRes = client().post().uri("/api/v1/delivery/zones")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryZoneRequest("Metro", "METRO-1", "IN", true))
                .retrieve().toEntity(String.class);
        assertThat(zoneRes.getStatusCode().value()).isEqualTo(201);
        UUID zoneId = UUID.fromString(objectMapper.readTree(zoneRes.getBody()).get("data").get("id").asText());

        client().post().uri("/api/v1/delivery/postal-codes")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new PostalCodeRequest(zoneId, "560001", "IN", true))
                .retrieve().toBodilessEntity();

        var methodRes = client().post().uri("/api/v1/delivery/methods")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryMethodRequest("STANDARD", "Standard Delivery", 3, 5, true))
                .retrieve().toEntity(String.class);
        UUID methodId = UUID.fromString(objectMapper.readTree(methodRes.getBody()).get("data").get("id").asText());

        client().post().uri("/api/v1/delivery/fee-rules")
                .header("X-User-Id", adminId).header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryFeeRuleRequest(zoneId, methodId, new BigDecimal("50.00"), new BigDecimal("1000.00"), true))
                .retrieve().toBodilessEntity();

        // 3. Serviceable postal code check
        var svcRes = client().get()
                .uri("/api/v1/delivery/serviceability?postalCode=560001&country=IN")
                .retrieve().toEntity(String.class);
        JsonNode svcData = objectMapper.readTree(svcRes.getBody()).get("data");
        assertThat(svcData.get("serviceable").asBoolean()).isTrue();
        assertThat(svcData.get("availableMethods").size()).isEqualTo(1);

        // 4. Quote below free threshold -> fee 50.00, quoteId + expiresAt present
        var quoteBelow = client().post().uri("/api/v1/delivery/quote")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryQuoteRequest("560001", "IN", new BigDecimal("500.00"), "STANDARD"))
                .retrieve().toEntity(String.class);
        JsonNode q1 = objectMapper.readTree(quoteBelow.getBody()).get("data");
        assertThat(q1.get("serviceable").asBoolean()).isTrue();
        assertThat(q1.get("deliveryFee").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(q1.get("quoteId").asText()).isNotBlank();
        assertThat(q1.get("expiresAt").asText()).isNotBlank();
        assertThat(q1.get("estimatedMinDays").asInt()).isEqualTo(3);

        // 5. Quote at/above free threshold -> fee 0.00
        var quoteFree = client().post().uri("/api/v1/delivery/quote")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryQuoteRequest("560001", "IN", new BigDecimal("1200.00"), "STANDARD"))
                .retrieve().toEntity(String.class);
        JsonNode q2 = objectMapper.readTree(quoteFree.getBody()).get("data");
        assertThat(q2.get("serviceable").asBoolean()).isTrue();
        assertThat(q2.get("deliveryFee").decimalValue()).isEqualByComparingTo("0.00");

        // 6. Non-serviceable postal code -> serviceable=false
        var nonSvc = client().get()
                .uri("/api/v1/delivery/serviceability?postalCode=999999&country=IN")
                .retrieve().toEntity(String.class);
        assertThat(objectMapper.readTree(nonSvc.getBody()).get("data").get("serviceable").asBoolean()).isFalse();

        var quoteNonSvc = client().post().uri("/api/v1/delivery/quote")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DeliveryQuoteRequest("999999", "IN", new BigDecimal("500.00"), "STANDARD"))
                .retrieve().toEntity(String.class);
        assertThat(objectMapper.readTree(quoteNonSvc.getBody()).get("data").get("serviceable").asBoolean()).isFalse();
    }
}
