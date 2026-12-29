# System Architecture

## 1. Overview

This document defines the target architecture for the Docker-based **E-Commerce Microservices Platform**, built as a monorepo with **9 independently runnable Spring Boot microservices**, **7 dedicated PostgreSQL databases**, **1 Redis instance**, **1 RabbitMQ broker**, and a **React + TypeScript + Vite + Tailwind CSS** frontend.

> **Payment Scope Exclusion:** Payment Service, payment gateway integration, payment processing, and refunds are **strictly excluded**. A successful checkout terminates in the `PENDING_PAYMENT` order state.

---

## 2. High-Level System Architecture

```mermaid
flowchart TB
    subgraph Client["Frontend (React + TypeScript + Vite + Tailwind)"]
        CustomerUI["Customer Storefront UI"]
        AdminUI["Admin Backoffice UI"]
    end

    Gateway["1. API Gateway (:8080)<br/>Spring Cloud Gateway Server MVC + Virtual Threads"]

    Client -->|"HTTPS / REST (JSON + JWT)"| Gateway

    subgraph CoreServices["Business Microservices (Spring Boot 4.2 / Java 25+)"]
        Auth["2. Auth Service (:8081)"]
        Customer["3. Customer Service (:8082)"]
        Product["4. Product Catalog Service (:8083)"]
        Inventory["5. Inventory Service (:8084)"]
        Cart["6. Cart Service (:8085)"]
        Order["7. Order Service (:8086)"]
        Notification["8. Notification Service (:8087)"]
        Delivery["9. Delivery Service (:8088)"]
    end

    Gateway --> Auth
    Gateway --> Customer
    Gateway --> Product
    Gateway --> Inventory
    Gateway --> Cart
    Gateway --> Order
    Gateway --> Notification
    Gateway --> Delivery

    %% Synchronous REST calls (RestClient)
    Order -->|"REST: Validate customer & address"| Customer
    Order -->|"REST: Validate products & prices"| Product
    Order -->|"REST: Fetch & clear cart"| Cart
    Order -->|"REST: Validate zone & fee"| Delivery
    Order -->|"REST: Reserve / release stock"| Inventory
    Cart -->|"REST: Fetch product snapshot"| Product

    %% Messaging
    RabbitMQ[("RabbitMQ (:5672)<br/>Topic Exchange: ecommerce.events")]
    Order -->|"Outbox -> Publish Order events"| RabbitMQ
    Inventory -->|"Outbox -> Publish Stock events"| RabbitMQ
    Delivery -->|"Outbox -> Publish Shipment events"| RabbitMQ
    Auth -->|"Publish UserRegistered"| RabbitMQ

    RabbitMQ -->|"Consume Order/Shipment/Auth events"| Notification
    RabbitMQ -->|"Consume OrderCancelled / Expired"| Inventory
    RabbitMQ -->|"Consume OrderReadyForDispatch"| Delivery

    %% Data Stores
    subgraph DataStores["Data Tier (Database-per-Service)"]
        AuthDB[("auth_db<br/>PostgreSQL")]
        CustomerDB[("customer_db<br/>PostgreSQL")]
        ProductDB[("product_db<br/>PostgreSQL")]
        InventoryDB[("inventory_db<br/>PostgreSQL")]
        OrderDB[("order_db<br/>PostgreSQL")]
        DeliveryDB[("delivery_db<br/>PostgreSQL")]
        NotificationDB[("notification_db<br/>PostgreSQL")]
        Redis[("Redis (:6379)<br/>Cart + Catalog Cache")]
    end

    Auth --- AuthDB
    Customer --- CustomerDB
    Product --- ProductDB
    Product --- Redis
    Inventory --- InventoryDB
    Order --- OrderDB
    Delivery --- DeliveryDB
    Notification --- NotificationDB
    Cart --- Redis
```

---

## 3. Verified Technology Stack & Dependency Compatibility

Compatibility was verified against official Spring Boot 4.2 and Spring Cloud 2026.0 documentation:

| Component | Version / Standard | Compatibility & Architectural Notes |
|---|---|---|
| **Java** | **Java 25 (LTS)** target (`maven.compiler.release=25`) | Host has JDK `27.0.1.1`. Spring Boot 4.2 officially supports Java 17 through Java 27. Targeting Java 25 bytecode runs cleanly on JDK 25 and JDK 27. |
| **Spring Boot** | **4.2.x** (Spring Framework 7.1, Spring Security 7.2) | Enables Java Virtual Threads (`spring.threads.virtual.enabled=true`). Uses `RestClient` and `RestTestClient` (`RestTemplate` / `TestRestTemplate` are deprecated in 4.2). |
| **Spring Cloud** | **2026.0.x (Paddington)** | Official release train for Spring Boot 4.2.x. |
| **API Gateway** | `spring-cloud-starter-gateway-server-webmvc` | Uses Servlet/WebMVC + Virtual Threads instead of WebFlux/Netty so all 9 services share one uniform Servlet security, exception, and OpenAPI model. |
| **JWT** | **JJWT `0.12.6+`** | `0.12.x+` is required for clean Java 25/27 compatibility. |
| **OpenAPI / Swagger** | **`springdoc-openapi-starter-webmvc-ui` `3.2.0` (v3.x)** | Spring Boot 4.x / Spring Framework 7 requires `springdoc-openapi` v3.x (v2.x causes `NoSuchMethodError`). |
| **Database & Migrations** | **PostgreSQL 17** + **Flyway** (`flyway-core`, `flyway-database-postgresql`) | Modularized PostgreSQL Flyway module required in modern Flyway. |
| **Cache & Cart Store** | **Redis 7** (`spring-boot-starter-data-redis`) | Primary store for Cart Service (TTL-backed) and read-through cache for Product Catalog Service. |
| **Messaging** | **RabbitMQ 4** (`spring-boot-starter-amqp`) | Topic exchange with dead-letter queues (DLQ) and consumer idempotency. |
| **Testing** | **JUnit 5, Mockito, Testcontainers** (`spring-boot-testcontainers`, `@ServiceConnection`) | Native Spring Boot 4.2 `@ServiceConnection` eliminates `@DynamicPropertySource` boilerplate. |
| **Frontend** | **React 19 + TypeScript + Vite + Tailwind CSS** | Served via Nginx in Docker or Vite dev server locally. |

---

## 4. Monorepo Structure

```text
ecommerce-platform/
├── backend/
│   ├── pom.xml                          # Parent POM (Spring Boot 4.2.x, Spring Cloud 2026.0.x, Java 25)
│   ├── shared-common/                   # Lightweight shared DTOs/exceptions/JWT claim constants (no DB/Spring Web coupling)
│   ├── api-gateway/                     # :8080
│   ├── auth-service/                    # :8081
│   ├── customer-service/                # :8082
│   ├── product-catalog-service/         # :8083
│   ├── inventory-service/               # :8084
│   ├── cart-service/                    # :8085
│   ├── order-service/                   # :8086
│   ├── notification-service/            # :8087
│   └── delivery-service/                # :8088
├── frontend/                            # React + TypeScript + Vite + Tailwind CSS (:3000)
├── docs/                                # Architecture & status documentation
├── docker-compose.yml                   # Local & full-stack orchestration
├── .env.example                         # Environment variable template (no secrets)
└── README.md
```

---

## 5. Key Architectural Decisions & Complexity Review

### 5.1 Why `gateway-server-mvc` + Virtual Threads instead of WebFlux?
- **Decision:** Use `spring-cloud-starter-gateway-server-webmvc` with `spring.threads.virtual.enabled=true`.
- **Rationale:** All 8 downstream services use Spring WebMVC + JPA (blocking JDBC). Using the MVC gateway keeps the entire backend on a single Servlet 6.1 + Spring Security + `springdoc-openapi` v3 stack, eliminating reactive context-propagation complexity while achieving high I/O concurrency via Java Virtual Threads.

### 5.2 Why Single PostgreSQL Server with 7 Isolated Logical Databases?
- **Decision:** Run one PostgreSQL container in Docker Compose hosting 7 separate logical databases (`auth_db`, `customer_db`, `product_db`, `inventory_db`, `order_db`, `delivery_db`, `notification_db`), each with its own dedicated DB user/role and schema permissions.
- **Rationale:** Running 7 separate PostgreSQL containers on a 7.56 GB RAM Windows host would exhaust memory. Logical database isolation with distinct credentials strictly enforces the **no cross-service DB access** rule while keeping Docker memory footprint under control.

### 5.3 Why Static Docker Service Discovery instead of Eureka?
- **Decision:** Use Docker Compose DNS (`http://order-service:8086`) and Spring Cloud LoadBalancer / `RestClient` properties instead of adding a Netflix Eureka discovery server.
- **Rationale:** Adding Eureka introduces a 10th JVM service (~300–500 MB RAM) with no functional benefit when Docker Compose DNS already resolves service names reliably.

### 5.4 Why Orchestrated Checkout + Choreography Compensation?
- **Decision:** `Order Service` synchronously orchestrates checkout validation and stock reservation (`Customer` -> `Product` -> `Cart` -> `Delivery` -> `Inventory`), then persists the order as `PENDING_PAYMENT` and writes an outbox event. Expiration, cancellation, delivery dispatch, and notifications run asynchronously via RabbitMQ.
- **Rationale:** Synchronous checkout validation gives the user immediate feedback (out-of-stock, unserviceable address, price mismatch) in one HTTP call, while the Transactional Outbox + RabbitMQ guarantees reliable downstream state propagation without distributed 2PC locks.

### 5.5 Clean Architecture Inside Each Service
Every backend service follows a uniform 4-layer package structure:
- `api` (REST controllers, request/response DTOs, validation annotations, `@RestControllerAdvice` exception handler)
- `application` (use-case services, Saga/outbox/idempotency coordinators, DTO mappers)
- `domain` (entities, domain enums, business rules, repository interfaces)
- `infrastructure` (JPA repositories, Flyway migrations, `RestClient` adapters, RabbitMQ publishers/consumers, Redis adapters)
