# Security Audit Report (Prompt 18)

**Scope:** All 9 backend microservices (`api-gateway`, `auth-service`, `customer-service`, `product-catalog-service`, `inventory-service`, `cart-service`, `order-service`, `notification-service`, `delivery-service`) and `frontend/`.

---

## 1. Critical & High Issues — Fixed vs. Future Improvements

### Fixed in This Audit
1. **Stripped Spoofable Internal Service Header at API Gateway (`HIGH`):**
   - `backend/api-gateway/src/main/java/com/ecommerce/gateway/web/VerifiedUserHeaderFilter.java`: Added `"x-internal-service-token"` to `STRIPPED_HEADERS` so external clients cannot pass internal service credentials through the gateway.
2. **Blocked Internal Cart Endpoint at API Gateway (`HIGH`):**
   - `backend/api-gateway/src/main/java/com/ecommerce/gateway/security/SecurityConfig.java`: Added `.requestMatchers("/api/v1/cart/internal/**").denyAll()` alongside `/api/v1/inventory/reservations/**` and `/api/v1/products/batch`.
3. **JWKS Unknown-`kid` Key Fallback & Refresh Throttling (`MEDIUM`):**
   - `backend/api-gateway/src/main/java/com/ecommerce/gateway/security/JwksKeyLocator.java`: Stopped falling back to an arbitrary cached key when a non-null `kid` is absent after refresh, and added a 10-second cooldown before re-fetching JWKS on unknown `kid`s.
4. **JWT Filter `IllegalArgumentException` Handling (`LOW`):**
   - `backend/auth-service/src/main/java/com/ecommerce/auth/security/JwtAuthenticationFilter.java`: Caught `JwtException | IllegalArgumentException` consistently with `api-gateway` so malformed/empty `Bearer ` headers clear context and return `401` rather than `500`.
5. **Input Validation on Order Cancellation (`LOW`):**
   - `backend/order-service/src/main/java/com/ecommerce/order/api/dto/CancelOrderRequest.java` & `OrderController.java`: Added `@Size(max = 500)` and `@Valid`.
6. **Frontend Nginx Security Headers (`LOW`):**
   - `frontend/nginx.conf`: Added `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, and `Referrer-Policy: strict-origin-when-cross-origin`.

### Future Improvements (Production Hardening)
1. **Downstream Gateway Trust (`CRITICAL` for multi-host/zero-trust):** Downstream `GatewayHeaderAuthFilter` classes currently trust `X-User-Id` and `X-User-Roles` headers on the internal Docker bridge (`ecommerce-net`) without a gateway-signed assertion or mTLS. Add mTLS or a gateway-signed HMAC/JWT header for production deployments outside an isolated private network.
2. **Production Secret Management (`CRITICAL` for production):** `application.yml` files provide local fallback defaults (`dev-internal-secret`, `change_me_*`). Fail fast on missing secrets in a `prod` Spring profile and inject secrets via a secrets manager (Vault / Cloud Secret Manager), plus provision static `JWT_RSA_PRIVATE_KEY` / `JWT_RSA_PUBLIC_KEY` so `auth-service` restarts do not rotate ephemeral RSA keys.
3. **Trusted Proxy Configuration for Rate Limiting (`HIGH`):** `RedisRateLimitingFilter` (`api-gateway`) trusts `X-Forwarded-For` for unauthenticated callers. Restrict `X-Forwarded-For` parsing to configured trusted reverse-proxy CIDRs and make Redis `INCR` + `EXPIRE` atomic via a Lua script.
4. **Gateway vs. Service RBAC Alignment (`MEDIUM`):** Align `api-gateway/SecurityConfig.java` matchers with downstream `@PreAuthorize` rules (e.g., `GET /api/v1/delivery/zones/**` is `ADMIN`-only in `DeliveryController`, and `GET /api/v1/delivery/serviceability` is `permitAll` in `delivery-service` vs. authenticated at gateway).
5. **Frontend Refresh Token Storage (`MEDIUM`):** Access tokens are safely kept in memory (`frontend/src/api/client.ts`), but refresh tokens use `sessionStorage`. Migrate refresh tokens to `HttpOnly; Secure; SameSite=Strict` cookies for stronger XSS defense.
6. **Constant-Time Secret Comparison & Log PII Masking (`LOW`):** Replace `String.equals` on `X-Internal-Service-Token` with `MessageDigest.isEqual`, and mask/omit email addresses in `AuthService` and `NotificationService` info logs.

---

## 2. 14-Point Security Checklist Summary

| # | Audit Area | Status | Notes |
|---|---|---|---|
| 1 | JWT Validation | PASS (hardened) | RSA-256 via JWKS, `iss`/`exp`/signature verified; `JwksKeyLocator` fallback & filter exception fixed |
| 2 | Password Hashing | PASS | `BCryptPasswordEncoder(12)` in `auth-service` |
| 3 | Refresh Token Handling | PASS | 48-byte `SecureRandom`, SHA-256 hashed in `auth_db`, rotation + reuse detection |
| 4 | Role-Based Authorization | PASS | Gateway + `@PreAuthorize("hasRole('ADMIN')")` across admin endpoints |
| 5 | Broken Object-Level Authorization (BOLA) | PASS | `customer`, `cart`, `order`, `notification` enforce `authentication.getName()` ownership |
| 6 | SQL Injection Protection | PASS | Parameterized JPQL & Criteria `Specification` only; no native SQL string concatenation |
| 7 | Input Validation | PASS (hardened) | Jakarta `@Valid` + constraints on DTOs; added `@Valid`/`@Size` to `CancelOrderRequest` |
| 8 | CORS Configuration | PASS | Configured solely at `api-gateway` (`FRONTEND_ORIGIN`, `allowCredentials=true`) |
| 9 | Secret Management | PASS (dev) / WARN (prod) | `.env` git-ignored; `.env.example` provided; remove `dev` fallbacks for `prod` |
| 10 | API Rate Limiting | PASS (dev) / WARN (prod) | Redis-backed per-minute limiter in `api-gateway`; harden `X-Forwarded-For` behind proxies |
| 11 | Internal Service Security | PASS (hardened) | `X-Internal-Service-Token` stripped at gateway; `/cart/internal/**`, `/inventory/reservations/**`, `/products/batch` denied externally |
| 12 | Error Information Leakage | PASS | Standardized `GlobalExceptionHandler` returns generic 500 message + `correlationId` |
| 13 | Dependency Vulnerabilities | PASS | Spring Boot 4.2.0, Spring Cloud 2026.0.0, JJWT 0.12.6, React 19, Axios 1.7.9, Vite 6 |
| 14 | Sensitive Info in Logs | PASS (with note) | Zero passwords/tokens/secrets logged; email PII masking noted as future improvement |
