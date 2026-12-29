package com.ecommerce.auth;

import com.ecommerce.auth.api.dto.*;
import com.ecommerce.auth.domain.*;
import com.ecommerce.auth.security.JwtProperties;
import com.ecommerce.auth.security.JwtService;
import com.ecommerce.auth.security.RsaKeyProvider;
import io.jsonwebtoken.Jwts;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private RsaKeyProvider rsaKeyProvider;
    @Autowired
    private JwtProperties jwtProperties;
    @Autowired
    private ObjectMapper objectMapper;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    void fullAuthLifecycleAndSecurityFlow() throws Exception {
        String email = "customer-" + UUID.randomUUID() + "@example.com";

        // 1. Register
        var regEntity = client().post()
                .uri("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RegisterRequest(email, "Password123!", "Test Customer"))
                .retrieve()
                .toEntity(String.class);
        assertThat(regEntity.getStatusCode().value()).isEqualTo(201);

        JsonNode regJson = objectMapper.readTree(regEntity.getBody()).get("data");
        UUID userId = UUID.fromString(regJson.get("userId").asText());
        String accessToken = regJson.get("accessToken").asText();
        String refreshToken1 = regJson.get("refreshToken").asText();

        // Verify refresh token is stored hashed, not plaintext
        assertThat(refreshTokenRepository.findByTokenHash(refreshToken1)).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash(jwtService.hashToken(refreshToken1))).isPresent();

        // 2. Duplicate registration -> 409 Conflict
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RegisterRequest(email, "Password123!", "Test Customer"))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Conflict.class);

        // 3. Invalid password -> 401 Unauthorized
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new LoginRequest(email, "WrongPassword!"))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // 4. Valid login -> 200 OK
        var loginEntity = client().post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new LoginRequest(email, "Password123!"))
                .retrieve()
                .toEntity(String.class);
        assertThat(loginEntity.getStatusCode().value()).isEqualTo(200);

        // 5. /me authenticated -> 200 OK; unauthenticated -> 401
        var meEntity = client().get()
                .uri("/api/v1/auth/me")
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .toEntity(String.class);
        assertThat(meEntity.getStatusCode().value()).isEqualTo(200);
        assertThat(meEntity.getBody()).contains(email);

        assertThatThrownBy(() -> client().get()
                .uri("/api/v1/auth/me")
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // 6. Expired JWT -> 401 Unauthorized
        String expiredJwt = Jwts.builder()
                .header().keyId(rsaKeyProvider.getKeyId()).and()
                .issuer(jwtProperties.issuer())
                .subject(userId.toString())
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .issuedAt(Date.from(Instant.now().minusSeconds(3600)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(rsaKeyProvider.getPrivateKey(), Jwts.SIG.RS256)
                .compact();

        assertThatThrownBy(() -> client().get()
                .uri("/api/v1/auth/me")
                .header("Authorization", "Bearer " + expiredJwt)
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // 7. JWKS endpoint exposes public key only
        var jwksEntity = client().get()
                .uri("/.well-known/jwks.json")
                .retrieve()
                .toEntity(String.class);
        assertThat(jwksEntity.getStatusCode().value()).isEqualTo(200);
        assertThat(jwksEntity.getBody()).contains("\"kty\":\"RSA\"", "\"alg\":\"RS256\"");
        assertThat(jwksEntity.getBody()).doesNotContain("\"d\":");

        // 8. Refresh token rotation
        var refreshEntity = client().post()
                .uri("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RefreshRequest(refreshToken1))
                .retrieve()
                .toEntity(String.class);
        assertThat(refreshEntity.getStatusCode().value()).isEqualTo(200);
        String refreshToken2 = objectMapper.readTree(refreshEntity.getBody())
                .get("data").get("refreshToken").asText();
        assertThat(refreshToken2).isNotEqualTo(refreshToken1);

        // Reusing rotated refreshToken1 fails with 401
        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RefreshRequest(refreshToken1))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // 9. Logout revokes refresh token
        var login2 = client().post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new LoginRequest(email, "Password123!"))
                .retrieve()
                .toEntity(String.class);
        JsonNode login2Data = objectMapper.readTree(login2.getBody()).get("data");
        String access2 = login2Data.get("accessToken").asText();
        String refresh3 = login2Data.get("refreshToken").asText();

        var logoutRes = client().post()
                .uri("/api/v1/auth/logout")
                .header("Authorization", "Bearer " + access2)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new LogoutRequest(refresh3))
                .retrieve()
                .toBodilessEntity();
        assertThat(logoutRes.getStatusCode().value()).isEqualTo(200);

        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RefreshRequest(refresh3))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);

        // 10. Role authorization: CUSTOMER gets 403 on admin endpoint; ADMIN gets 200
        assertThatThrownBy(() -> client().put()
                .uri("/api/v1/auth/users/" + userId + "/roles")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateRolesRequest(Set.of(RoleName.ADMIN)))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);

        String adminEmail = "admin-" + UUID.randomUUID() + "@example.com";
        Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();
        User admin = new User(UUID.randomUUID(), adminEmail,
                passwordEncoder.encode("AdminPass123!"), "Admin User", AccountStatus.ACTIVE);
        admin.getRoles().add(adminRole);
        userRepository.save(admin);

        var adminLogin = client().post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new LoginRequest(adminEmail, "AdminPass123!"))
                .retrieve()
                .toEntity(String.class);
        String adminToken = objectMapper.readTree(adminLogin.getBody())
                .get("data").get("accessToken").asText();

        var roleUpdate = client().put()
                .uri("/api/v1/auth/users/" + userId + "/roles")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateRolesRequest(Set.of(RoleName.CUSTOMER, RoleName.ADMIN)))
                .retrieve()
                .toEntity(String.class);
        assertThat(roleUpdate.getStatusCode().value()).isEqualTo(200);
        assertThat(roleUpdate.getBody()).contains("ADMIN");

        // Disable user -> login fails
        var statusUpdate = client().patch()
                .uri("/api/v1/auth/users/" + userId + "/status")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateStatusRequest(AccountStatus.DISABLED))
                .retrieve()
                .toEntity(String.class);
        assertThat(statusUpdate.getStatusCode().value()).isEqualTo(200);

        assertThatThrownBy(() -> client().post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new LoginRequest(email, "Password123!"))
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);
    }
}
