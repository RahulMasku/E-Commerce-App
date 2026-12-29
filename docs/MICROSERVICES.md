# Microservices Specification

This document specifies all **9 independent microservices** in detail. Every service is an independently runnable Spring Boot 4.2 application with its own database (or Redis store), Flyway migrations (where applicable), OpenAPI documentation (`/v3/api-docs`, `/swagger-ui.html`), and clean layered architecture.

---

## 1. API Gateway (`api-gateway`, Port `8080`)

- **Business Responsibilities:** Single public entry point for the React frontend; routes requests to downstream services, validates JWT signatures at the edge, enforces coarse-grained rate limiting/CORS, and forwards user identity headers (`X-User-Id`, `X-User-Roles`, `X-Correlation-Id`).
- **Features:** Path-based routing, centralized CORS configuration, JWT verification filter, correlation ID injection, aggregated Swagger/OpenAPI links, health aggregation.
- **REST Endpoints:**
  - Routes `/api/v1/auth/**` -> `auth-service:8081`
  - Routes `/api/v1/customers/**` -> `customer-service:8082`
  - Routes `/api/v1/products/**`, `/api/v1/categories/**` -> `product-catalog-service:8083`
  - Routes `/api/v1/inventory/**` -> `inventory-service:8084`
  - Routes `/api/v1/cart/**` -> `cart-service:8085`
  - Routes `/api/v1/orders/**` -> `order-service:8086`
  - Routes `/api/v1/notifications/**` -> `notification-service:8087`
  - Routes `/api/v1/delivery/**` -> `delivery-service:8088`
  - `GET /actuator/health`
- **Database Ownership:** None (stateless edge proxy).
- **Database Tables:** None.
- **Dependencies:** `spring-cloud-starter-gateway-server-webmvc`, `spring-boot-starter-security`, `jjwt`, `springdoc-openapi-starter-webmvc-ui`.
- **Communication:** Synchronous HTTP forwarding to all 8 backend services via Docker DNS.
- **Security Requirements:** Validates `Authorization: Bearer <token>` on protected routes; permits public routes (`/api/v1/auth/**`, `GET /api/v1/products/**`, `GET /api/v1/categories/**`, `POST /api/v1/delivery/quote`). Strips untrusted incoming `X-User-*` headers before injecting verified claims.
- **Error Handling:** Returns standardized RFC 7807 `ProblemDetail` JSON (`401` invalid/expired JWT, `404` unknown route, `503` downstream unavailable).
- **Events Published / Consumed:** None.

---

## 2. Auth Service (`auth-service`, Port `8081`)

- **Business Responsibilities:** User registration, credential authentication, JWT access token & refresh token issuance, token revocation, and role assignment (`CUSTOMER`, `ADMIN`).
- **Features:** BCrypt password hashing, JWT access tokens (short-lived, e.g., 15 min), opaque/hashed refresh tokens stored in `auth_db` (7 days), role-based claims, logout/revocation.
- **REST Endpoints:**
  - `POST /api/v1/auth/register` (Public)
  - `POST /api/v1/auth/login` (Public)
  - `POST /api/v1/auth/refresh` (Public)
  - `POST /api/v1/auth/logout` (Authenticated)
  - `GET /api/v1/auth/me` (Authenticated)
  - `PUT /api/v1/auth/users/{userId}/role` (`ADMIN`)
- **Database Ownership:** `auth_db` (PostgreSQL).
- **Database Tables:** `users`, `roles`, `user_roles`, `refresh_tokens`, `outbox_events`.
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-security`, `spring-boot-starter-data-jpa`, `spring-boot-starter-amqp`, `flyway-core`, `flyway-database-postgresql`, `jjwt`.
- **Communication:** Synchronous REST from API Gateway; asynchronous event publishing to RabbitMQ.
- **Security Requirements:** Passwords hashed with BCrypt (strength 12); JWT signed with HS256/RS256 secret from env var; admin endpoints restricted to `ROLE_ADMIN`.
- **Error Handling:** `400` validation errors, `401` bad credentials / expired refresh token, `409` duplicate email.
- **Events Published:** `auth.user.registered` (triggers Customer profile creation/welcome notification).
- **Events Consumed:** None.

---

## 3. Customer Service (`customer-service`, Port `8082`)

- **Business Responsibilities:** Owns customer profiles and customer shipping addresses (explicitly separated from Delivery Service).
- **Features:** Profile auto-creation or registration, profile updates, multi-address book management, default shipping address selection, address ownership validation.
- **REST Endpoints:**
  - `GET /api/v1/customers/me` (`CUSTOMER`)
  - `PUT /api/v1/customers/me` (`CUSTOMER`)
  - `GET /api/v1/customers/me/addresses` (`CUSTOMER`)
  - `POST /api/v1/customers/me/addresses` (`CUSTOMER`)
  - `PUT /api/v1/customers/me/addresses/{addressId}` (`CUSTOMER`)
  - `DELETE /api/v1/customers/me/addresses/{addressId}` (`CUSTOMER`)
  - `GET /api/v1/customers/{customerId}/addresses/{addressId}` (Internal / `ADMIN` / Owner — used by Order Service)
  - `GET /api/v1/customers` (`ADMIN`)
- **Database Ownership:** `customer_db` (PostgreSQL).
- **Database Tables:** `customers`, `customer_addresses`.
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-security`, `spring-boot-starter-data-jpa`, `spring-boot-starter-amqp`, `flyway-core`, `flyway-database-postgresql`.
- **Communication:** Consumes `auth.user.registered` to initialize empty customer profile; serves REST queries from Order Service during checkout.
- **Security Requirements:** Customers can only access/modify their own profile and addresses (`userId` from JWT must match); `ADMIN` can list customers.
- **Error Handling:** `403` cross-customer access attempt, `404` customer/address not found, `400` invalid address fields.
- **Events Published:** None.
- **Events Consumed:** `auth.user.registered`.

---

## 4. Product Catalog Service (`product-catalog-service`, Port `8083`)

- **Business Responsibilities:** Owns product master data, categories, pricing, SKUs, and active/inactive catalog status.
- **Features:** Category hierarchy, product CRUD (Admin), paginated search/filter by category/price/keyword (Customer), Redis read-through caching for hot product details, batch product lookup for Cart & Order validation.
- **REST Endpoints:**
  - `GET /api/v1/categories` (Public)
  - `POST /api/v1/categories` (`ADMIN`)
  - `GET /api/v1/products` (Public, paginated + filtered)
  - `GET /api/v1/products/{productId}` (Public, cached in Redis)
  - `POST /api/v1/products/batch` (Internal / Authenticated — batch lookup by IDs for Order/Cart)
  - `POST /api/v1/products` (`ADMIN`)
  - `PUT /api/v1/products/{productId}` (`ADMIN`)
  - `DELETE /api/v1/products/{productId}` (`ADMIN` — soft delete `active=false`)
- **Database Ownership:** `product_db` (PostgreSQL) + Redis cache (`product:{id}`, TTL 10 min).
- **Database Tables:** `categories`, `products`.
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-data-redis`, `spring-boot-starter-security`, `flyway-core`, `flyway-database-postgresql`.
- **Communication:** Serves synchronous REST requests from Gateway, Cart Service, and Order Service.
- **Security Requirements:** Read endpoints are public; write/admin endpoints require `ROLE_ADMIN`.
- **Error Handling:** `404` product/category not found, `409` duplicate SKU/slug, `400` negative price or invalid payload.
- **Events Published / Consumed:** None (cache invalidated on `PUT`/`DELETE` in-service).

---

## 5. Inventory Service (`inventory-service`, Port `8084`)

- **Business Responsibilities:** Owns stock levels, stock reservations (with TTL), reservation confirmations, and reservation releases.
- **Features:** Optimistic locking (`@Version`) on stock rows, atomic multi-item stock reservation for an order, idempotent reservation by `orderId`, automatic release on order expiry/cancellation.
- **REST Endpoints:**
  - `GET /api/v1/inventory/{productId}` (Public / Authenticated)
  - `PUT /api/v1/inventory/{productId}` (`ADMIN` — adjust stock)
  - `POST /api/v1/inventory/reservations` (Internal / `Order Service` — reserve items for `orderId`)
  - `POST /api/v1/inventory/reservations/{orderId}/release` (Internal / `Order Service` — compensating release)
  - `POST /api/v1/inventory/reservations/{orderId}/confirm` (Internal / `ADMIN` — commit reserved stock)
- **Database Ownership:** `inventory_db` (PostgreSQL).
- **Database Tables:** `inventory_items`, `stock_reservations`, `outbox_events`, `processed_events`.
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-amqp`, `spring-boot-starter-security`, `flyway-core`, `flyway-database-postgresql`.
- **Communication:** Synchronous REST from Order Service for reservation during checkout; asynchronous RabbitMQ listener for `order.cancelled` and `order.expired` compensating releases.
- **Security Requirements:** Stock adjustment and confirmation require `ROLE_ADMIN` or internal service token; read stock is public/authenticated.
- **Error Handling:** `409 Conflict` when `available_quantity < requested_quantity` or optimistic lock retry exhausted; `404` SKU not found.
- **Events Published:** `inventory.reserved`, `inventory.released`, `inventory.reservation.failed`.
- **Events Consumed:** `order.cancelled`, `order.expired`.

---

## 6. Cart Service (`cart-service`, Port `8085`)

- **Business Responsibilities:** Manages per-customer shopping carts in Redis with fast read/write and automatic expiration.
- **Features:** Add item, update quantity, remove item, clear cart, refresh product price/title snapshot from Product Catalog Service, 7-day sliding TTL in Redis.
- **REST Endpoints:**
  - `GET /api/v1/cart` (`CUSTOMER`)
  - `POST /api/v1/cart/items` (`CUSTOMER`)
  - `PUT /api/v1/cart/items/{productId}` (`CUSTOMER`)
  - `DELETE /api/v1/cart/items/{productId}` (`CUSTOMER`)
  - `DELETE /api/v1/cart` (`CUSTOMER` or Internal from Order Service on checkout)
- **Database Ownership:** **Redis** (`cart:{userId}` hash/JSON key, TTL 7 days). No PostgreSQL database.
- **Database Tables:** None (Redis keys only).
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-data-redis`, `spring-boot-starter-security`, `springdoc-openapi-starter-webmvc-ui`.
- **Communication:** Synchronous `RestClient` call to Product Catalog Service (`GET /api/v1/products/{id}`) to validate product existence and price when adding items; called by Order Service during checkout.
- **Security Requirements:** Authenticated `CUSTOMER` (cart key scoped strictly to `X-User-Id` from JWT).
- **Error Handling:** `404` product not found or item not in cart, `400` quantity <= 0, `503` Redis unavailable.
- **Events Published / Consumed:** None.

---

## 7. Order Service (`order-service`, Port `8086`)

- **Business Responsibilities:** Checkout Saga coordinator, order lifecycle management, idempotent order creation, transactional outbox publisher, and unpaid order expiration scheduler.
- **Features:**
  - Validates `Idempotency-Key` header to prevent duplicate orders on retries.
  - Orchestrates checkout: validates customer & address (`Customer Service`), validates products & authoritative prices (`Product Catalog Service`), reads cart (`Cart Service`), validates delivery method & fee (`Delivery Service`), reserves stock (`Inventory Service`).
  - Persists order in `PENDING_PAYMENT` state + outbox event in a single local ACID transaction, then clears cart.
  - Scheduled job expires `PENDING_PAYMENT` orders past `payment_expires_at` (e.g., 15 minutes) and emits `order.expired` to release inventory.
  - Supports customer cancellation (`PENDING_PAYMENT` -> `CANCELLED`) and admin status transitions (`PENDING_PAYMENT` -> `CONFIRMED` -> `PROCESSING` -> `SHIPPED` -> `DELIVERED`).
- **REST Endpoints:**
  - `POST /api/v1/orders/checkout` (`CUSTOMER`, requires `Idempotency-Key` header)
  - `GET /api/v1/orders` (`CUSTOMER` — own orders; `ADMIN` — all orders)
  - `GET /api/v1/orders/{orderId}` (`CUSTOMER` owner or `ADMIN`)
  - `POST /api/v1/orders/{orderId}/cancel` (`CUSTOMER` owner or `ADMIN`)
  - `PATCH /api/v1/orders/{orderId}/status` (`ADMIN`)
- **Database Ownership:** `order_db` (PostgreSQL).
- **Database Tables:** `orders`, `order_items`, `idempotency_records`, `outbox_events`.
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-amqp`, `spring-boot-starter-security`, `flyway-core`, `flyway-database-postgresql`.
- **Communication:** Synchronous `RestClient` to Customer, Product Catalog, Cart, Delivery, and Inventory services; publishes `order.*` events via Outbox -> RabbitMQ.
- **Security Requirements:** Customers can only view/cancel their own orders; status updates beyond cancellation require `ROLE_ADMIN`.
- **Error Handling:** `400` empty cart / invalid address / unserviceable delivery, `409` insufficient stock or idempotency conflict (different payload with same key), `422` invalid state transition.
- **Events Published:** `order.created` (state `PENDING_PAYMENT`), `order.cancelled`, `order.expired`, `order.confirmed`.
- **Events Consumed:** `delivery.shipment.updated` (updates order to `SHIPPED` / `DELIVERED`).

---

## 8. Notification Service (`notification-service`, Port `8087`)

- **Business Responsibilities:** Consumes domain events and dispatches customer notifications (email/in-app log) with full audit history and idempotent event handling.
- **Features:** Event-driven notification templates, persisted notification log in `notification_db`, customer notification inbox API, duplicate event deduplication via `processed_events`.
- **REST Endpoints:**
  - `GET /api/v1/notifications/me` (`CUSTOMER`)
  - `PATCH /api/v1/notifications/{notificationId}/read` (`CUSTOMER`)
  - `GET /api/v1/notifications` (`ADMIN`)
- **Database Ownership:** `notification_db` (PostgreSQL).
- **Database Tables:** `notifications`, `processed_events`.
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-amqp`, `spring-boot-starter-security`, `flyway-core`, `flyway-database-postgresql`.
- **Communication:** Primarily asynchronous RabbitMQ consumer; exposes REST endpoints for viewing/marking notifications read.
- **Security Requirements:** Customers can only read/mark their own notifications; `ADMIN` can view notification audit logs.
- **Error Handling:** Failed message processing retries with RabbitMQ backoff, then routes to Dead-Letter Queue (`notification.dlq`).
- **Events Published:** None.
- **Events Consumed:** `auth.user.registered`, `order.created`, `order.cancelled`, `order.expired`, `order.confirmed`, `delivery.shipment.updated`.

---

## 9. Delivery Service (`delivery-service`, Port `8088`)

- **Business Responsibilities:** Owns delivery zones, serviceability rules (by postal code/region), delivery methods (`STANDARD`, `EXPRESS`), delivery fee calculation, and shipment tracking lifecycle.
- **Features:** Delivery quote & serviceability check endpoint (used by frontend and Order Service), admin management of zones/methods, shipment creation upon `order.confirmed`, shipment status progression (`PENDING_DISPATCH` -> `IN_TRANSIT` -> `OUT_FOR_DELIVERY` -> `DELIVERED`).
- **REST Endpoints:**
  - `POST /api/v1/delivery/quote` (Public / `CUSTOMER` — validates postal code serviceability and returns available methods + fee)
  - `GET /api/v1/delivery/zones` (Public / `ADMIN`)
  - `POST /api/v1/delivery/zones` (`ADMIN`)
  - `PUT /api/v1/delivery/zones/{zoneId}` (`ADMIN`)
  - `GET /api/v1/delivery/shipments/order/{orderId}` (`CUSTOMER` owner or `ADMIN`)
  - `PATCH /api/v1/delivery/shipments/{shipmentId}/status` (`ADMIN`)
- **Database Ownership:** `delivery_db` (PostgreSQL).
- **Database Tables:** `delivery_zones`, `delivery_methods`, `shipments`, `outbox_events`, `processed_events`.
- **Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-amqp`, `spring-boot-starter-security`, `flyway-core`, `flyway-database-postgresql`.
- **Communication:** Synchronous REST for quote/serviceability validation from Order Service and Frontend; asynchronous RabbitMQ for shipment creation and status events.
- **Security Requirements:** Quote and zone listing are public; zone/method CRUD and shipment status updates require `ROLE_ADMIN`.
- **Error Handling:** `400` unserviceable postal code, `404` zone/shipment not found, `422` invalid shipment transition.
- **Events Published:** `delivery.shipment.updated`.
- **Events Consumed:** `order.confirmed`.
