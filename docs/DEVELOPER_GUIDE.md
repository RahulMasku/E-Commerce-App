# Developer Guide

Engineering conventions, architectural boundaries, and workflow for extending or maintaining the platform.

---

## 1. Architectural Rules
1. **No Shared Domain Library:** Each of the 9 services is independently buildable and owns its own DTOs, domain entities, and exceptions. Never share JPA entities across services.
2. **Database Isolation:** Each stateful service connects only to its own PostgreSQL database (or Redis). Cross-service reads/writes must go through REST APIs or RabbitMQ events.
3. **Gateway-First Security:** `api-gateway` validates JWTs via `auth-service` JWKS, strips client-supplied `X-User-*` and `X-Internal-Service-Token` headers, and forwards verified identity headers. Internal service-to-service endpoints require `X-Internal-Service-Token`.
4. **Payment Exclusion:** `PENDING_PAYMENT` is the final successful checkout state. Do not add `PAID` states or payment provider integrations.

---

## 2. Engineering Standards (All 9 Services)
- **Standard Envelopes:** All controllers return `ApiResponse<T>`; all exceptions map through `GlobalExceptionHandler` to `ApiErrorResponse` with `correlationId`.
- **Correlation IDs:** `CorrelationIdFilter` propagates `X-Correlation-Id` across HTTP requests and MDC logs (`[cid=...]`).
- **Actuator Health:** Every service exposes `/actuator/health`, `/actuator/health/liveness`, and `/actuator/health/readiness`.
- **Flyway Migrations:** Schema changes go in `src/main/resources/db/migration/V<N>__<description>.sql` with `spring.jpa.hibernate.ddl-auto: validate`.

See [ENGINEERING_STANDARDS.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/ENGINEERING_STANDARDS.md).

---

## 3. Checkout Saga & Outbox Pattern
- `OrderService.checkout()` does **not** hold a database transaction open while making REST calls.
- Short ACID writes live in `OrderPersistenceService`:
  1. Persist `Order` in `PENDING_INVENTORY`.
  2. Call `inventory-service` (`PESSIMISTIC_WRITE` atomic batch reservation).
  3. On success, save `OrderReservationReference`, transition to `PENDING_PAYMENT`, save immutable `OrderItem` snapshots, and write `order.created` to `outbox_events`.
  4. On failure, release any reservation and mark `OUT_OF_STOCK`.
- `OutboxPublisher` polls `outbox_events` every `1000ms` and publishes to RabbitMQ `ecommerce.events`.
- `OrderExpiryScheduler` polls every `30000ms` for expired `PENDING_PAYMENT` orders (default 15-minute window), releases inventory, marks `EXPIRED`, and emits `order.expired`.

---

## 4. Testing Conventions
- **Backend:** JUnit 5 + Mockito for unit tests; Testcontainers (PostgreSQL 17, Redis 7, RabbitMQ 4) for `*IntegrationTest.java`.
- **Frontend:** Vitest + React Testing Library (`frontend/src/test/App.test.tsx`).
- Always run `.\mvnw.cmd test` in `backend/` and `npm test -- --run; npm run build` in `frontend/` before committing changes.
