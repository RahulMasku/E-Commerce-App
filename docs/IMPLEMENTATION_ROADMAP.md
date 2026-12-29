# Implementation Roadmap

Development proceeds **strictly one phase at a time**. Each phase must compile, pass automated unit/integration tests, and update `docs/PROJECT_STATUS.md` and `README.md` before moving to the next phase.

---

## Phase 1: Monorepo Foundation & Infrastructure
- Set up parent `backend/pom.xml` (Spring Boot 4.2.x, Spring Cloud 2026.0.x, Java 25, JJWT `0.12.6+`, `springdoc-openapi` v3.x, Testcontainers).
- Create `backend/shared-common` (RFC 7807 `ProblemDetail` helpers, correlation ID constants, JWT claim constants).
- Configure `docker-compose.yml` infrastructure services (`postgres` with 7 DB init script, `redis`, `rabbitmq`) and `.env.example`.
- **Exit Criteria:** `mvn clean verify` passes on parent + `shared-common`; infrastructure containers start healthy.

## Phase 2: API Gateway & Auth Service
- Implement `auth-service` (`auth_db`, Flyway, BCrypt, JWT + refresh tokens, `outbox_events`, OpenAPI).
- Implement `api-gateway` (`gateway-server-mvc` + Virtual Threads, JWT filter, routing, CORS).
- **Exit Criteria:** Unit + Testcontainers integration tests pass for register, login, refresh, logout, and gateway JWT enforcement.

## Phase 3: Customer & Delivery Services
- Implement `customer-service` (`customer_db`, Flyway, profiles, addresses, `auth.user.registered` consumer).
- Implement `delivery-service` (`delivery_db`, Flyway, zones, methods, fee quote API, shipment tracking).
- **Exit Criteria:** Unit + Testcontainers tests pass for address CRUD, serviceability quote calculation, and event consumption.

## Phase 4: Product Catalog, Inventory & Cart Services
- Implement `product-catalog-service` (`product_db`, Flyway, Redis caching, batch lookup).
- Implement `inventory-service` (`inventory_db`, Flyway, optimistic locking, atomic reservation/release).
- Implement `cart-service` (Redis TTL storage, Product Catalog `RestClient` integration).
- **Exit Criteria:** Unit + Testcontainers (Postgres + Redis) tests pass for catalog caching, concurrent stock reservation, and cart operations.

## Phase 5: Order Service (Checkout Saga, Outbox, Idempotency & Expiry)
- Implement `order-service` (`order_db`, Flyway, `RestClient` Saga orchestration, `Idempotency-Key`, transactional outbox poller, `PENDING_PAYMENT` expiration scheduler).
- Wire `inventory-service` and `delivery-service` RabbitMQ consumers/publishers.
- **Exit Criteria:** End-to-end Saga integration tests (Testcontainers Postgres + RabbitMQ + WireMock/MockRestServiceServer) verify `PENDING_PAYMENT`, idempotent retries, stock conflict `409`, and expiration stock release.

## Phase 6: Notification Service & Full Backend Integration
- Implement `notification-service` (`notification_db`, Flyway, RabbitMQ consumer with `processed_events` deduplication, DLQ, inbox API).
- Add Dockerfiles for all 9 backend services and verify full backend Compose startup.
- **Exit Criteria:** All 9 services pass tests and respond healthy via API Gateway.

## Phase 7: React Frontend (Customer & Admin UIs)
- Build React + TypeScript + Vite + Tailwind CSS app:
  - Customer Storefront (catalog, cart, addresses, delivery quote, checkout with `Idempotency-Key`, `PENDING_PAYMENT` order view, notifications).
  - Admin Backoffice (products, categories, inventory, delivery zones, orders, shipments).
- **Exit Criteria:** Frontend builds cleanly (`npm run build`), runs in Docker Nginx, and works end-to-end against API Gateway.
