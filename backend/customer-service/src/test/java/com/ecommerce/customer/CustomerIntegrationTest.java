package com.ecommerce.customer;

import com.ecommerce.customer.api.dto.*;
import com.ecommerce.customer.domain.AddressType;
import com.ecommerce.customer.domain.CustomerStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class CustomerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void fullCustomerProfileAddressesValidationAndAuthorizationFlow() throws Exception {
        UUID user1 = UUID.randomUUID();
        UUID user2 = UUID.randomUUID();

        // 1. Unauthenticated request -> 401
        assertThatThrownBy(() -> client().get().uri("/api/v1/customers/me").retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // 2. Create profile -> 201
        var createRes = client().post()
                .uri("/api/v1/customers/me")
                .header("X-User-Id", user1.toString())
                .header("X-User-Roles", "ROLE_CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateProfileRequest("cust1-" + user1 + "@example.com", "Alice Smith", "+919876543210"))
                .retrieve()
                .toEntity(String.class);
        assertThat(createRes.getStatusCode().value()).isEqualTo(201);

        // 3. View & update profile + contact
        var meRes = client().get()
                .uri("/api/v1/customers/me")
                .header("X-User-Id", user1.toString())
                .retrieve()
                .toEntity(String.class);
        assertThat(meRes.getBody()).contains("Alice Smith");

        var updateRes = client().put()
                .uri("/api/v1/customers/me")
                .header("X-User-Id", user1.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateProfileRequest("Alice Updated", "+919999999999"))
                .retrieve()
                .toEntity(String.class);
        assertThat(updateRes.getBody()).contains("Alice Updated");

        var contactRes = client().put()
                .uri("/api/v1/customers/me/contact")
                .header("X-User-Id", user1.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateContactRequest("+918888888888"))
                .retrieve()
                .toEntity(String.class);
        assertThat(contactRes.getBody()).contains("+918888888888");

        // 4. Invalid phone number -> 400 Bad Request
        assertThatThrownBy(() -> client().put()
                .uri("/api/v1/customers/me/contact")
                .header("X-User-Id", user1.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateContactRequest("not-a-phone"))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.BadRequest.class);

        // 5. Add multiple addresses, edit, set default, delete
        var addr1Res = client().post()
                .uri("/api/v1/customers/me/addresses")
                .header("X-User-Id", user1.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AddressRequest("Alice", "+918888888888", "Line 1", null,
                        "Bengaluru", "KA", "IN", "560001", AddressType.HOME, false))
                .retrieve()
                .toEntity(String.class);
        assertThat(addr1Res.getStatusCode().value()).isEqualTo(201);
        String addr1Id = objectMapper.readTree(addr1Res.getBody()).get("data").get("id").asText();

        var addr2Res = client().post()
                .uri("/api/v1/customers/me/addresses")
                .header("X-User-Id", user1.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AddressRequest("Alice Work", "+917777777777", "Tech Park", "Floor 4",
                        "Bengaluru", "KA", "IN", "560103", AddressType.WORK, false))
                .retrieve()
                .toEntity(String.class);
        String addr2Id = objectMapper.readTree(addr2Res.getBody()).get("data").get("id").asText();

        // Set addr2 as default
        var defRes = client().patch()
                .uri("/api/v1/customers/me/addresses/" + addr2Id + "/default")
                .header("X-User-Id", user1.toString())
                .retrieve()
                .toEntity(String.class);
        assertThat(defRes.getBody()).contains("\"isDefault\":true");

        // Edit addr1
        var editRes = client().put()
                .uri("/api/v1/customers/me/addresses/" + addr1Id)
                .header("X-User-Id", user1.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AddressRequest("Alice Home", "+918888888888", "New Line 1", null,
                        "Mumbai", "MH", "IN", "400001", AddressType.HOME, false))
                .retrieve()
                .toEntity(String.class);
        assertThat(editRes.getBody()).contains("Mumbai");

        // 6. Cross-customer isolation: user2 cannot access user1's address -> 403 or 404
        assertThatThrownBy(() -> client().get()
                .uri("/api/v1/customers/" + user1 + "/addresses/" + addr1Id)
                .header("X-User-Id", user2.toString())
                .header("X-User-Roles", "ROLE_CUSTOMER")
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        // 7. ADMIN operations: CUSTOMER gets 403, ADMIN gets 200
        assertThatThrownBy(() -> client().get()
                .uri("/api/v1/customers")
                .header("X-User-Id", user1.toString())
                .header("X-User-Roles", "ROLE_CUSTOMER")
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        var adminList = client().get()
                .uri("/api/v1/customers")
                .header("X-User-Id", user2.toString())
                .header("X-User-Roles", "ROLE_ADMIN")
                .retrieve()
                .toEntity(String.class);
        assertThat(adminList.getStatusCode().value()).isEqualTo(200);
        assertThat(adminList.getBody()).contains(user1.toString());

        var statusRes = client().patch()
                .uri("/api/v1/customers/" + user1 + "/status")
                .header("X-User-Id", user2.toString())
                .header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateCustomerStatusRequest(CustomerStatus.SUSPENDED))
                .retrieve()
                .toEntity(String.class);
        assertThat(statusRes.getBody()).contains("SUSPENDED");

        // Delete addr1
        var delRes = client().delete()
                .uri("/api/v1/customers/me/addresses/" + addr1Id)
                .header("X-User-Id", user1.toString())
                .retrieve()
                .toEntity(String.class);
        assertThat(delRes.getStatusCode().value()).isEqualTo(200);
    }
}
