package com.ecommerce.product;

import com.ecommerce.product.api.dto.*;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ProductCatalogIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void fullCatalogCrudSearchFilteringAndAuthorizationFlow() throws Exception {
        String adminId = UUID.randomUUID().toString();
        String custId = UUID.randomUUID().toString();

        // 1. Authorization: CUSTOMER cannot create category -> 403
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/categories")
                .header("X-User-Id", custId)
                .header("X-User-Roles", "ROLE_CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CategoryRequest("Electronics", "electronics", "Gadgets", null))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        // 2. ADMIN creates categories
        var cat1Res = client().post()
                .uri("/api/v1/categories")
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CategoryRequest("Electronics", "electronics-" + UUID.randomUUID(), "Gadgets", null))
                .retrieve()
                .toEntity(String.class);
        assertThat(cat1Res.getStatusCode().value()).isEqualTo(201);
        UUID cat1Id = UUID.fromString(objectMapper.readTree(cat1Res.getBody()).get("data").get("id").asText());

        // 3. Invalid negative price -> 400 Bad Request
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/products")
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ProductRequest("SKU-NEG", "Bad", "bad", "Desc", "Brand",
                        new BigDecimal("-10.00"), "INR", cat1Id, null))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.BadRequest.class);

        // 4. ADMIN creates two products
        String sku1 = "SKU-" + UUID.randomUUID().toString().substring(0, 8);
        var p1Res = client().post()
                .uri("/api/v1/products")
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ProductRequest(sku1, "Wireless Headphones", "wireless-headphones-" + sku1,
                        "Noise cancelling", "SoundMax", new BigDecimal("2999.00"), "INR", cat1Id, null))
                .retrieve()
                .toEntity(String.class);
        assertThat(p1Res.getStatusCode().value()).isEqualTo(201);
        UUID p1Id = UUID.fromString(objectMapper.readTree(p1Res.getBody()).get("data").get("id").asText());

        String sku2 = "SKU-" + UUID.randomUUID().toString().substring(0, 8);
        var p2Res = client().post()
                .uri("/api/v1/products")
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ProductRequest(sku2, "Mechanical Keyboard", "mech-keyboard-" + sku2,
                        "RGB switches", "KeyPro", new BigDecimal("4999.00"), "INR", cat1Id, null))
                .retrieve()
                .toEntity(String.class);
        UUID p2Id = UUID.fromString(objectMapper.readTree(p2Res.getBody()).get("data").get("id").asText());

        // 5. Add & remove product image
        var imgRes = client().post()
                .uri("/api/v1/products/" + p1Id + "/images")
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ProductImageRequest("https://cdn.example.com/hp.jpg", "Headphones", 1, true))
                .retrieve()
                .toEntity(String.class);
        assertThat(imgRes.getStatusCode().value()).isEqualTo(201);
        UUID imgId = UUID.fromString(objectMapper.readTree(imgRes.getBody()).get("data").get("id").asText());

        // 6. Search, filter by price, sort & paginate (public)
        var searchRes = client().get()
                .uri("/api/v1/products?q=Headphones&minPrice=2000&maxPrice=4000&sort=price,asc&page=0&size=10")
                .retrieve()
                .toEntity(String.class);
        assertThat(searchRes.getStatusCode().value()).isEqualTo(200);
        JsonNode content = objectMapper.readTree(searchRes.getBody()).get("data").get("content");
        assertThat(content.size()).isEqualTo(1);
        assertThat(content.get(0).get("name").asText()).isEqualTo("Wireless Headphones");

        // 7. Deactivate / soft-delete p2 -> public cannot see it, ADMIN can
        client().delete()
                .uri("/api/v1/products/" + p2Id)
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .retrieve()
                .toBodilessEntity();

        assertThatThrownBy(() -> client().get()
                .uri("/api/v1/products/" + p2Id)
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.NotFound.class);

        var adminViewInactive = client().get()
                .uri("/api/v1/products/" + p2Id)
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .retrieve()
                .toEntity(String.class);
        assertThat(adminViewInactive.getBody()).contains("\"active\":false");

        // 8. Batch lookup (Internal)
        var batchRes = client().post()
                .uri("/api/v1/products/batch")
                .header("X-Internal-Service-Token", "dev-internal-secret")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new BatchProductRequest(List.of(p1Id, p2Id)))
                .retrieve()
                .toEntity(String.class);
        assertThat(batchRes.getStatusCode().value()).isEqualTo(200);
        assertThat(objectMapper.readTree(batchRes.getBody()).get("data").size()).isEqualTo(2);

        // Delete image
        client().delete()
                .uri("/api/v1/products/" + p1Id + "/images/" + imgId)
                .header("X-User-Id", adminId)
                .header("X-User-Roles", "ROLE_ADMIN")
                .retrieve()
                .toBodilessEntity();
    }
}
