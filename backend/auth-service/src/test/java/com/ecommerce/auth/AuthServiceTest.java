package com.ecommerce.auth;

import com.ecommerce.auth.api.dto.LoginRequest;
import com.ecommerce.auth.api.dto.RefreshRequest;
import com.ecommerce.auth.api.dto.RegisterRequest;
import com.ecommerce.auth.application.AuthService;
import com.ecommerce.auth.common.exception.BusinessException;
import com.ecommerce.auth.domain.*;
import com.ecommerce.auth.security.JwtProperties;
import com.ecommerce.auth.security.JwtService;
import com.ecommerce.auth.security.RsaKeyProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        JwtProperties props = new JwtProperties("test-issuer", "test-kid", 900, 604800, "", "");
        RsaKeyProvider keyProvider = new RsaKeyProvider(props);
        jwtService = new JwtService(keyProvider, props);
        authService = new AuthService(userRepository, roleRepository, refreshTokenRepository,
                passwordEncoder, jwtService, props);
    }

    @Test
    void registerHashesPasswordAndStoresHashedRefreshToken() {
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.CUSTOMER)).thenReturn(Optional.of(new Role(RoleName.CUSTOMER)));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = authService.register(new RegisterRequest("Alice@Example.com", "StrongPass123!", "Alice"));

        assertThat(res.email()).isEqualTo("alice@example.com");
        assertThat(res.roles()).containsExactly("CUSTOMER");
        assertThat(res.accessToken()).isNotBlank();
        assertThat(res.refreshToken()).isNotBlank();
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User(UUID.randomUUID(), "alice@example.com",
                passwordEncoder.encode("StrongPass123!"), "Alice", AccountStatus.ACTIVE);
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@example.com", "WrongPass!")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void refreshRejectsExpiredToken() {
        User user = new User(UUID.randomUUID(), "alice@example.com", "hash", "Alice", AccountStatus.ACTIVE);
        String raw = "expired-raw-token";
        RefreshToken expired = new RefreshToken(
                UUID.randomUUID(), user, jwtService.hashToken(raw), Instant.now().minusSeconds(60));
        when(refreshTokenRepository.findByTokenHash(jwtService.hashToken(raw))).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest(raw)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("expired");
    }
}
