package com.ecommerce.auth.application;

import com.ecommerce.auth.api.dto.*;
import com.ecommerce.auth.common.exception.BusinessException;
import com.ecommerce.auth.common.exception.ResourceNotFoundException;
import com.ecommerce.auth.domain.*;
import com.ecommerce.auth.security.JwtProperties;
import com.ecommerce.auth.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException("Email is already registered", HttpStatus.CONFLICT);
        }

        Role customerRole = roleRepository.findByName(RoleName.CUSTOMER)
                .orElseThrow(() -> new IllegalStateException("Default CUSTOMER role not seeded"));

        User user = new User(
                UUID.randomUUID(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                AccountStatus.ACTIVE
        );
        user.getRoles().add(customerRole);
        userRepository.save(user);

        log.info("Registered new customer userId={} email={}", user.getId(), user.getEmail());
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new BusinessException("Invalid email or password", HttpStatus.UNAUTHORIZED));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException("Invalid email or password", HttpStatus.UNAUTHORIZED);
        }

        ensureActive(user);
        log.info("User logged in userId={}", user.getId());
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        String tokenHash = jwtService.hashToken(request.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException("Invalid refresh token", HttpStatus.UNAUTHORIZED));

        if (existing.isRevoked()) {
            // Reuse of a revoked/rotated token: revoke all active tokens for this user for safety
            refreshTokenRepository.revokeAllActiveByUserId(existing.getUser().getId());
            log.warn("Detected reuse of revoked refresh token for userId={}; revoked all active tokens",
                    existing.getUser().getId());
            throw new BusinessException("Refresh token has been revoked", HttpStatus.UNAUTHORIZED);
        }

        if (existing.isExpired()) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new BusinessException("Refresh token has expired", HttpStatus.UNAUTHORIZED);
        }

        User user = existing.getUser();
        ensureActive(user);

        String newRawRefreshToken = jwtService.generateOpaqueRefreshToken();
        String newTokenHash = jwtService.hashToken(newRawRefreshToken);

        existing.setRevoked(true);
        existing.setReplacedByTokenHash(newTokenHash);
        refreshTokenRepository.save(existing);

        RefreshToken nextToken = new RefreshToken(
                UUID.randomUUID(),
                user,
                newTokenHash,
                Instant.now().plusSeconds(jwtProperties.refreshExpirationSeconds())
        );
        refreshTokenRepository.save(nextToken);

        String accessToken = jwtService.generateAccessToken(user);
        return toAuthResponse(user, accessToken, newRawRefreshToken);
    }

    @Transactional
    public void logout(UUID userId, LogoutRequest request) {
        String tokenHash = jwtService.hashToken(request.refreshToken());
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (!token.getUser().getId().equals(userId)) {
                throw new BusinessException("Refresh token does not belong to current user", HttpStatus.FORBIDDEN);
            }
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        });
        log.info("User logged out userId={}", userId);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse updateUserRoles(UUID userId, Set<RoleName> roleNames) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.getRoles().clear();
        for (RoleName roleName : roleNames) {
            Role role = roleRepository.findByName(roleName)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleName));
            user.getRoles().add(role);
        }
        userRepository.save(user);
        log.info("Updated roles for userId={} roles={}", userId, roleNames);
        return toProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse updateUserStatus(UUID userId, AccountStatus status) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setStatus(status);
        userRepository.save(user);
        if (status != AccountStatus.ACTIVE) {
            refreshTokenRepository.revokeAllActiveByUserId(userId);
        }
        log.info("Updated status for userId={} status={}", userId, status);
        return toProfileResponse(user);
    }

    private AuthResponse issueTokenPair(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();
        String tokenHash = jwtService.hashToken(rawRefreshToken);

        RefreshToken refreshToken = new RefreshToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                Instant.now().plusSeconds(jwtProperties.refreshExpirationSeconds())
        );
        refreshTokenRepository.save(refreshToken);
        return toAuthResponse(user, accessToken, rawRefreshToken);
    }

    private void ensureActive(User user) {
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException("Account is " + user.getStatus().name().toLowerCase(), HttpStatus.UNAUTHORIZED);
        }
    }

    private AuthResponse toAuthResponse(User user, String accessToken, String rawRefreshToken) {
        return new AuthResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                extractRoleNames(user),
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtProperties.accessExpirationSeconds()
        );
    }

    private UserProfileResponse toProfileResponse(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getStatus(),
                extractRoleNames(user)
        );
    }

    private List<String> extractRoleNames(User user) {
        return user.getRoles().stream()
                .map(r -> r.getName().name())
                .sorted()
                .toList();
    }
}
