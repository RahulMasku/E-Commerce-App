# E-Commerce Microservices Platform

A complete, Docker-based e-commerce microservices platform built with **Java 25**, **Spring Boot 4.2.0**, **Spring Cloud 2026.0.0**, **PostgreSQL 17**, **Redis 7**, **RabbitMQ 4**, **Mailpit**, and a **React + TypeScript + Vite + Tailwind CSS** frontend.

> **Payment Scope:** Payment Service, payment gateway integration, payment processing, and refunds are strictly excluded. The final successful checkout state is `PENDING_PAYMENT`.

---

## 1. Project Overview

This platform implements a production-structured e-commerce backend split into **9 independent microservices** behind a centralized **API Gateway**, paired with a responsive **Customer Storefront & Admin Dashboard**:
- **Database-per-service** isolation (7 PostgreSQL databases + Redis for Cart).
- **Synchronous REST** for queries and Saga checkout validation/reservation.
- **Asynchronous RabbitMQ events** (`ecommerce.events` topic exchange + Transactional Outbox) for reliable email notifications.
- **RSA-signed JWT authentication** with JWKS verification, refresh token rotation, and role-based authorization (`CUSTOMER`, `ADMIN`).

---

## 2. Architecture Diagram

```mermaid
flowchart LR
    UI["React + Vite Frontend (:3000)"] --> GW["API Gateway (:8080)"]

    GW --> AUTH["Auth Service (:8081)"]
    GW --> CUST["Customer Service (:8082)"]
    GW --> CAT["Product Catalog (:8083)"]
    GW --> INV["Inventory Service (:8084)"]
    GW --> CART["Cart Service (:8085)"]
    GW --> ORD["Order Service (:8086)"]
    GW --> NOTIF["Notification Service (:8087)"]
    GW --> DEL["Delivery Service (:8088)"]

    ORD -->|"REST"| CUST
    ORD -->|"REST"| CAT
    ORD -->|"REST"| CART
    ORD -->|"REST + Internal Token"| INV
    ORD -->|"REST"| DEL
    CART -->|"REST"| CAT
    GW -->|"JWKS"| AUTH

    AUTH --> DB1[("auth_db")]
    CUST --> DB2[("customer_db")]
    CAT --> DB3[("product_db")]
    INV --> DB4[("inventory_db")]
    ORD --> DB5[("order_db")]
    DEL --> DB6[("delivery_db")]
    NOTIF --> DB7[("notification_db")]

    CART --> REDIS[("Redis (:6379)")]
    GW -->|"Rate Limit"| REDIS
    ORD -->|"Outbox -> ecommerce.events"| MQ["RabbitMQ (:5672 / :15672)"]
    MQ -->|"notification.events.q + DLQ"| NOTIF
    NOTIF -->|"SMTP (:1025)"| MAIL["Mailpit (:8025)"]
```

---

## 3. Microservice Responsibilities

| # | Service | Port | Data Store | Responsibilities |
|---|---|---|---|---|
| 1 | `api-gateway` | `8080` | Redis (rate limit) | Single entry point, JWT validation (JWKS), RBAC routing, CORS, correlation IDs, rate limiting |
| 2 | `auth-service` | `8081` | `auth_db` | Registration, login, BCrypt(12), RSA JWTs, JWKS (`/.well-known/jwks.json`), refresh rotation/logout |
| 3 | `customer-service` | `8082` | `customer_db` | Customer profile, contact info, multiple delivery addresses, default address |
| 4 | `product-catalog-service` | `8083` | `product_db` | Categories, products, SKUs, pricing, images, PostgreSQL search/filter/sort/pagination |
| 5 | `inventory-service` | `8084` | `inventory_db` | Stock levels, atomic batch reservations (`PESSIMISTIC_WRITE`), release, audit trail |
| 6 | `cart-service` | `8085` | Redis | Customer cart with TTL, authoritative price/active checks from Catalog, subtotal calculation |
| 7 | `order-service` | `8086` | `order_db` | Checkout Saga (`PENDING_INVENTORY` -> `PENDING_PAYMENT`), idempotency, cancellation, 15m expiry, outbox |
| 8 | `notification-service` | `8087` | `notification_db` | RabbitMQ consumer (`ecommerce.events`), idempotent `ProcessedEvent`, HTML emails via Mailpit + DLQ |
| 9 | `delivery-service` | `8088` | `delivery_db` | Delivery zones, serviceable postal codes, delivery methods, configurable fee rules & quotes |

---

## 4. Technology Stack

- **Backend:** Java 25, Spring Boot 4.2.0, Spring Cloud 2026.0.0, Spring Security, JJWT 0.12.6, Spring Data JPA, Flyway, SpringDoc OpenAPI / Swagger
- **Databases & Messaging:** PostgreSQL 17, Redis 7, RabbitMQ 4 (Topic Exchange + DLX/DLQ), Mailpit
- **Frontend:** React 19, TypeScript, Vite 6, Tailwind CSS v4, React Router v7, TanStack Query v5, Axios
- **Testing & DevOps:** JUnit 5, Mockito, Testcontainers, Vitest, Docker, Docker Compose, Maven Wrapper (`mvnw.cmd`)

---

## 5. Folder Structure

```text
E-Commerce App/
├── backend/
│   ├── pom.xml                        # Root Maven BOM & multi-module reactor
│   ├── mvnw / mvnw.cmd                # Maven Wrapper
│   ├── api-gateway/
│   ├── auth-service/
│   ├── customer-service/
│   ├── product-catalog-service/
│   ├── inventory-service/
│   ├── cart-service/
│   ├── order-service/
│   ├── notification-service/
│   └── delivery-service/
├── frontend/                          # React + TypeScript + Vite + Tailwind CSS + Nginx
├── infrastructure/                    # Postgres init SQL & RabbitMQ definitions
├── postman/                           # Postman collection & local Docker environment
├── docs/                              # Architecture, API, DB, Security, E2E & Troubleshooting docs
├── scripts/                           # PowerShell helper scripts (infra-start/status/stop)
├── docker-compose.yml                 # 'infra' and 'full' profiles
├── .env.example                       # Environment template (copy to .env)
└── README.md
```

---

## 6. Installation Requirements (Windows)

- **Java JDK 25** (or 27 with `--release 25`, `JAVA_HOME` configured)
- **Git**
- **Node.js 20+ & npm** (for running/building frontend locally)
- **Docker Desktop** with **WSL 2** backend and **Docker Compose v2** (`docker compose version`)
- **Maven Wrapper** (`backend\mvnw.cmd` is included; no global Maven install required)

See [SETUP_GUIDE.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/SETUP_GUIDE.md) for step-by-step installation and verification instructions.

---

## 7. Environment Configuration

Copy `.env.example` to `.env` (`.env` is git-ignored; never commit real credentials):

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Key variables in `.env`:
- PostgreSQL credentials (`POSTGRES_USER`, `POSTGRES_PASSWORD`, and per-service DB credentials)
- Redis password (`REDIS_PASSWORD`, host port `6380` -> container `6379`)
- RabbitMQ credentials (`RABBITMQ_USER`, `RABBITMQ_PASS`)
- Security (`INTERNAL_SERVICE_SECRET`, optional `JWT_RSA_PRIVATE_KEY` / `JWT_RSA_PUBLIC_KEY`)
- JVM memory tuning for local Docker (`JAVA_TOOL_OPTIONS=-XX:+UseSerialGC -Xms32m -Xmx128m -XX:MaxMetaspaceSize=80m`)

---

## 8. Docker Setup

`docker-compose.yml` defines two profiles:
- `infra`: PostgreSQL 17, Redis 7, RabbitMQ 4 Management, and Mailpit.
- `full`: All 4 infrastructure containers + all 9 microservices + React/Nginx frontend (14 containers total).

Only essential host ports are exposed on `127.0.0.1`: Frontend (`3000`), API Gateway (`8080`), PostgreSQL (`5432`), Redis (`6380`), RabbitMQ (`5672` / `15672`), and Mailpit (`8025`).

---

## 9. Database Architecture

Each stateful service owns a dedicated PostgreSQL database in `ecommerce-postgres` initialized by `infrastructure/postgres/init-databases.sql` and managed by **Flyway**:
- `auth_db`, `customer_db`, `product_db`, `inventory_db`, `order_db`, `delivery_db`, `notification_db`
- **Redis** stores customer carts (`cart:{customerId}`) and API Gateway rate-limit counters.

See [DATABASE_DESIGN.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/DATABASE_DESIGN.md).

---

## 10. API Gateway Routes

All client traffic enters through `http://localhost:8080`:
- `/api/v1/auth/**` -> `auth-service:8081`
- `/api/v1/customers/**` -> `customer-service:8082`
- `/api/v1/products/**`, `/api/v1/categories/**` -> `product-catalog-service:8083`
- `/api/v1/inventory/**` -> `inventory-service:8084`
- `/api/v1/cart/**` -> `cart-service:8085`
- `/api/v1/orders/**` -> `order-service:8086`
- `/api/v1/notifications/**` -> `notification-service:8087`
- `/api/v1/delivery/**` -> `delivery-service:8088`

Internal endpoints (`/api/v1/inventory/reservations/**`, `/api/v1/products/batch`, `/api/v1/cart/internal/**`) are denied at the gateway (`403 Forbidden`). See [API_REFERENCE.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/API_REFERENCE.md).

---

## 11. Authentication Flow

1. User registers (`POST /api/v1/auth/register`) or logs in (`POST /api/v1/auth/login`).
2. `auth-service` hashes passwords with `BCryptPasswordEncoder(12)`, issues an **RS256 JWT access token**, and stores a **SHA-256 hashed refresh token** in `auth_db`.
3. `api-gateway` fetches the public key from `auth-service/.well-known/jwks.json`, validates signature/issuer/expiry, strips untrusted client headers, and injects `X-User-Id`, `X-User-Email`, and `X-User-Roles`.
4. `POST /api/v1/auth/refresh` rotates the refresh token and revokes all user tokens if reuse is detected; `POST /api/v1/auth/logout` revokes the token.

---

## 12. Service-to-Service Communication

- **Cart -> Catalog:** Validates active product status and authoritative prices.
- **Order -> Customer, Cart, Catalog, Delivery, Inventory:** Orchestrates checkout over internal Docker DNS names; internal-only calls pass `X-Internal-Service-Token`.

---

## 13. RabbitMQ Events

- Topic Exchange: `ecommerce.events` (Dead-Letter Exchange: `ecommerce.dlx` -> `notification.dlq`).
- Events published by `order-service` via Transactional Outbox (`outbox_events` table polled every 1s):
  - `order.created`, `order.cancelled`, `order.expired`
- Consumed by `notification-service` (`notification.events.q`) with `ProcessedEvent` idempotency and 3-attempt exponential retry.

---

## 14. Inventory Reservation

`inventory-service` computes `available = total - reserved`, sorts `productId`s to prevent deadlocks, and acquires `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) locks to reserve all order items atomically. Failed reservations roll back completely with zero partial holds.

---

## 15. Cart Workflow

`cart-service` persists carts in Redis keyed by `customerId` with configurable TTL. Adding to cart does **not** reserve stock; `GET /api/v1/cart` re-validates active status and recalculates prices/subtotals from `product-catalog-service`.

---

## 16. Checkout Workflow

1. Client sends `POST /api/v1/orders/checkout` with `addressId`, `deliveryMethodCode`, and `Idempotency-Key`.
2. `order-service` validates customer, address, cart items, authoritative product prices, and delivery quote.
3. Creates order in `PENDING_INVENTORY`, calls `inventory-service` for atomic reservation, transitions to `PENDING_PAYMENT` (or compensates/marks `OUT_OF_STOCK` on failure), writes immutable `OrderItem` snapshots and `outbox_events`, and clears the cart.

---

## 17. Order Lifecycle

`PENDING_INVENTORY` -> `PENDING_PAYMENT` (final successful checkout state) -> `CANCELLED` (customer cancel) or `EXPIRED` (automatically after 15 minutes by `OrderExpiryScheduler`, releasing reserved inventory).

---

## 18. Notification Workflow

`notification-service` consumes `order.created`, `order.cancelled`, and `order.expired` from `notification.events.q`, checks `ProcessedEvent` for idempotency, fetches customer email if needed, renders HTML email templates, and delivers via Mailpit SMTP (`http://localhost:8025`). Notification failures never roll back orders.

---

## 19. Delivery Fee Calculation

`delivery-service` validates postal code serviceability (`GET /api/v1/delivery/serviceability`), evaluates configurable `DeliveryZone`, `DeliveryMethod`, and `DeliveryFeeRule` rules (base fee + free-delivery threshold), and returns a time-bound `DeliveryQuote` (`POST /api/v1/delivery/quote`).

---

## 20. Testing Instructions

Run the complete backend unit + Testcontainers suite (requires Docker running):
```powershell
cd backend
.\mvnw.cmd test
```

Run frontend unit tests and production build:
```powershell
cd frontend
npm test -- --run
npm run build
```

See [E2E_TEST_REPORT.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/E2E_TEST_REPORT.md) for all 10 live end-to-end test scenarios.

---

## 21. Postman Setup

1. Open Postman and import [ecommerce-platform.postman_collection.json](file:///c:/Users/rahul/Downloads/E-Commerce%20App/postman/ecommerce-platform.postman_collection.json).
2. Import [ecommerce-platform.postman_environment.json](file:///c:/Users/rahul/Downloads/E-Commerce%20App/postman/ecommerce-platform.postman_environment.json) and select **E-Commerce Local Docker**.
3. Run **02 - Auth Service -> Register Customer / Login**; test scripts automatically populate `accessToken`, `refreshToken`, `addressId`, `categoryId`, `productId`, and `orderId`.

---

## 22. Troubleshooting

Common Windows issues (port `6379` Redis conflict, Docker cold-start timing, `JAVA_HOME`, CRLF in `mvnw`, Mailpit/RabbitMQ checks) are documented in [TROUBLESHOOTING.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/TROUBLESHOOTING.md).

---

## 23. Windows PowerShell Commands (Quick Reference)

### Starting Infrastructure Only
```powershell
.\scripts\infra-start.ps1
.\scripts\infra-status.ps1
```

### Building Backend (All 9 Services)
```powershell
cd backend
.\mvnw.cmd clean compile
cd ..
```

### Starting Individual Services (Docker or Local)
```powershell
# Start a specific service in Docker (with its dependencies)
docker compose --profile full up -d --wait auth-service
```

### Starting the Complete Docker Application (All 14 Containers)
```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
docker compose --profile full config -q
docker compose --profile full build
docker compose --profile full up -d --wait
docker compose --profile full ps
```

### Checking Logs
```powershell
docker compose --profile full logs --tail=50
docker logs --tail 100 -f ecommerce-order-service
```

### Running Tests
```powershell
# Backend (JUnit 5 + Mockito + Testcontainers)
cd backend; .\mvnw.cmd test; cd ..

# Frontend (Vitest + TypeScript + Vite build)
cd frontend; npm test -- --run; npm run build; cd ..
```

### Stopping Containers Safely (Preserves Database Volumes)
```powershell
# Stop full stack (NEVER use 'docker compose down -v')
docker compose --profile full stop

# Or stop infra only
.\scripts\infra-stop.ps1
```

### Application URLs
- **Frontend (Storefront & Admin):** http://localhost:3000
- **API Gateway Health:** http://localhost:8080/actuator/health
- **RabbitMQ Management UI:** http://localhost:15672
- **Mailpit Email Dashboard:** http://localhost:8025

---

## Additional Documentation
- [SETUP_GUIDE.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/SETUP_GUIDE.md)
- [API_REFERENCE.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/API_REFERENCE.md)
- [DATABASE_DESIGN.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/DATABASE_DESIGN.md)
- [DEVELOPER_GUIDE.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/DEVELOPER_GUIDE.md)
- [TROUBLESHOOTING.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/TROUBLESHOOTING.md)
- [SECURITY_AUDIT.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/SECURITY_AUDIT.md)
- [CODE_QUALITY_REPORT.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/CODE_QUALITY_REPORT.md)
- [PERFORMANCE_REPORT.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/PERFORMANCE_REPORT.md)
- [PROJECT_STATUS.md](file:///c:/Users/rahul/Downloads/E-Commerce%20App/docs/PROJECT_STATUS.md)
