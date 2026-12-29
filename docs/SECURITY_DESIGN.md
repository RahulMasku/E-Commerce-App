# Security Design

## 1. Authentication & Authorization Architecture

- **Stateless JWT Authentication:** `Auth Service` issues signed JWT access tokens (`HS256` via JJWT `0.12.6+` using a 256-bit+ `JWT_SECRET` environment variable) and opaque refresh tokens stored as SHA-256 hashes in `auth_db.refresh_tokens`.
- **Token Lifetimes:**
  - Access Token: **15 minutes** (contains `sub` = `userId` UUID, `email`, `roles` = `["ROLE_CUSTOMER"]` or `["ROLE_ADMIN"]`, `iat`, `exp`).
  - Refresh Token: **7 days** (rotated on refresh; revocable on logout).
- **Gateway + Defense-in-Depth Validation:**
  1. `API Gateway` validates the JWT signature and expiration on all non-public routes.
  2. `API Gateway` strips any client-supplied `X-User-Id` / `X-User-Roles` headers, then injects verified `X-User-Id`, `X-User-Roles`, and `X-Correlation-Id`.
  3. Downstream services also configure Spring Security `OncePerRequestFilter` / resource-server validation and `@PreAuthorize` method security so no service trusts unauthenticated direct calls.

---

## 2. Authentication & Request Security Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant GW as API Gateway
    participant Auth as Auth Service
    participant Svc as Downstream Service

    User->>GW: POST /api/v1/auth/login (email, password)
    GW->>Auth: Forward login
    Auth-->>User: 200 OK (accessToken + refreshToken)

    User->>GW: GET /api/v1/orders (Authorization: Bearer <accessToken>)
    GW->>GW: Verify JWT signature & expiry
    GW->>GW: Strip incoming X-User-*, inject verified X-User-Id & X-User-Roles
    GW->>Svc: Forward request with Authorization + verified headers
    Svc->>Svc: Spring Security Filter sets SecurityContext + @PreAuthorize check
    Svc-->>User: 200 OK (Customer's own orders)
```

---

## 3. Role-Based Access Control (RBAC) Matrix

| Resource / Action | Public | `ROLE_CUSTOMER` | `ROLE_ADMIN` |
|---|---|---|---|
| `POST /api/v1/auth/register`, `login`, `refresh` | Allow | Allow | Allow |
| `GET /api/v1/products/**`, `/categories/**` | Allow | Allow | Allow |
| `POST / PUT / DELETE /api/v1/products/**`, `/categories/**` | Deny | Deny | Allow |
| `GET /api/v1/inventory/{productId}` | Allow | Allow | Allow |
| `PUT /api/v1/inventory/{productId}` | Deny | Deny | Allow |
| `GET / PUT /api/v1/customers/me/**` | Deny | Owner only | Allow |
| `GET /api/v1/customers` | Deny | Deny | Allow |
| `/api/v1/cart/**` | Deny | Owner only | Deny |
| `POST /api/v1/orders/checkout`, `cancel` | Deny | Owner only | Allow |
| `PATCH /api/v1/orders/{id}/status` | Deny | Deny | Allow |
| `POST /api/v1/delivery/quote`, `GET /zones` | Allow | Allow | Allow |
| `POST / PUT /api/v1/delivery/zones/**`, `PATCH /shipments/**` | Deny | Deny | Allow |
| `GET /api/v1/notifications/me` | Deny | Owner only | Allow |

---

## 4. Internal Service-to-Service Security

- Internal endpoints (such as `POST /api/v1/inventory/reservations` and `GET /api/v1/customers/{id}/addresses/{addressId}`) are **not exposed publicly** at the API Gateway (or blocked by Gateway route predicates) and require an `X-Internal-Service-Token` header (sourced from `INTERNAL_SERVICE_SECRET` env var) or an authenticated admin/user context.

---

## 5. Secrets & Configuration Hygiene

- All secrets (`JWT_SECRET`, `INTERNAL_SERVICE_SECRET`, per-service PostgreSQL passwords, `RABBITMQ_PASS`, `REDIS_PASSWORD`) are injected exclusively via environment variables.
- `.env.example` documents all required keys with placeholder values; `.env` is gitignored and never committed.
- Passwords are hashed using `BCryptPasswordEncoder(12)`.
- CORS at the API Gateway restricts origins to configured `FRONTEND_ORIGIN` (e.g. `http://localhost:3000`).
