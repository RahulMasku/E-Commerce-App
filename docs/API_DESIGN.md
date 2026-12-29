# API Design

## 1. Conventions & Standards

- **Base Path:** All public APIs are exposed through the API Gateway at `/api/v1/...`.
- **Content Type:** `application/json`.
- **Error Format:** Standard RFC 7807 `ProblemDetail` (`type`, `title`, `status`, `detail`, `instance`, `timestamp`, `correlationId`, plus `errors` map for field validation failures).
- **Pagination:** `?page=0&size=20&sort=createdAt,desc` returning `{ content, page, size, totalElements, totalPages }`.
- **Idempotency:** `POST /api/v1/orders/checkout` requires the `Idempotency-Key: <uuid>` HTTP header.
- **Tracing:** Every request receives or propagates `X-Correlation-Id`.
- **OpenAPI / Swagger:** Every service exposes `/v3/api-docs` and `/swagger-ui.html` via `springdoc-openapi-starter-webmvc-ui` v3.x.

---

## 2. API Gateway Routing Table (`:8080`)

| Gateway Path | Target Service | Auth Requirement |
|---|---|---|
| `/api/v1/auth/**` | `auth-service:8081` | Public (`register`, `login`, `refresh`), Authenticated (`logout`, `me`), `ADMIN` (`role`) |
| `/api/v1/customers/**` | `customer-service:8082` | `CUSTOMER` (`/me/**`), `ADMIN` (list/admin) |
| `/api/v1/products/**`, `/api/v1/categories/**` | `product-catalog-service:8083` | Public (`GET`), `ADMIN` (`POST`, `PUT`, `DELETE`) |
| `/api/v1/inventory/**` | `inventory-service:8084` | Public (`GET /{productId}`), `ADMIN` (`PUT`), Internal (`reservations`) |
| `/api/v1/cart/**` | `cart-service:8085` | `CUSTOMER` |
| `/api/v1/orders/**` | `order-service:8086` | `CUSTOMER` (checkout, own orders, cancel), `ADMIN` (all orders, status) |
| `/api/v1/notifications/**` | `notification-service:8087` | `CUSTOMER` (`/me/**`), `ADMIN` (`GET /`) |
| `/api/v1/delivery/**` | `delivery-service:8088` | Public (`POST /quote`, `GET /zones`), `CUSTOMER` (own shipment), `ADMIN` (zones/shipments) |

---

## 3. Core Endpoint Contracts

### 3.1 Auth Service (`/api/v1/auth`)
- `POST /register`: `{ email, password, fullName }` -> `201 Created` `{ userId, email, roles, accessToken, refreshToken }`
- `POST /login`: `{ email, password }` -> `200 OK` `{ accessToken, refreshToken, expiresInSeconds, roles }`
- `POST /refresh`: `{ refreshToken }` -> `200 OK` `{ accessToken, refreshToken, expiresInSeconds }`
- `POST /logout`: `{ refreshToken }` -> `204 No Content`
- `GET /me`: -> `200 OK` `{ userId, email, roles }`

### 3.2 Customer Service (`/api/v1/customers`)
- `GET /me`: -> `200 OK` `{ id, email, fullName, phone }`
- `PUT /me`: `{ fullName, phone }` -> `200 OK`
- `GET /me/addresses`: -> `200 OK` `[AddressResponse]`
- `POST /me/addresses`: `{ label, recipientName, line1, line2, city, state, postalCode, country, isDefault }` -> `201 Created`
- `PUT /me/addresses/{addressId}`: -> `200 OK`
- `DELETE /me/addresses/{addressId}`: -> `204 No Content`
- `GET /{customerId}/addresses/{addressId}`: (Internal / Owner / Admin) -> `200 OK` `AddressResponse`

### 3.3 Product Catalog Service (`/api/v1/products`, `/api/v1/categories`)
- `GET /categories`: -> `200 OK` `[CategoryResponse]`
- `POST /categories` (`ADMIN`): `{ name, slug, description, parentId }` -> `201 Created`
- `GET /products?categoryId=&q=&minPrice=&maxPrice=&page=&size=`: -> `200 OK` `Page<ProductResponse>`
- `GET /products/{productId}`: -> `200 OK` `ProductResponse`
- `POST /products/batch`: `{ productIds: [...] }` -> `200 OK` `[ProductResponse]`
- `POST /products` (`ADMIN`): `{ sku, name, slug, description, price, currency, categoryId, imageUrl }` -> `201 Created`
- `PUT /products/{productId}` (`ADMIN`): -> `200 OK`
- `DELETE /products/{productId}` (`ADMIN`): -> `204 No Content`

### 3.4 Inventory Service (`/api/v1/inventory`)
- `GET /{productId}`: -> `200 OK` `{ productId, availableQuantity, reservedQuantity, inStock }`
- `PUT /{productId}` (`ADMIN`): `{ availableQuantity }` -> `200 OK`
- `POST /reservations` (Internal): `{ orderId, expiresAt, items: [{ productId, quantity }] }` -> `201 Created` `{ reservationIds, status: "RESERVED" }`
- `POST /reservations/{orderId}/release` (Internal): -> `200 OK`
- `POST /reservations/{orderId}/confirm` (Internal / `ADMIN`): -> `200 OK`

### 3.5 Cart Service (`/api/v1/cart`)
- `GET /`: -> `200 OK` `{ customerId, items: [...], itemCount, estimatedSubtotal }`
- `POST /items`: `{ productId, quantity }` -> `200 OK` (returns updated cart)
- `PUT /items/{productId}`: `{ quantity }` -> `200 OK`
- `DELETE /items/{productId}`: -> `200 OK`
- `DELETE /`: -> `204 No Content`

### 3.6 Order Service (`/api/v1/orders`)
- `POST /checkout` (`Idempotency-Key` required):
  - Request: `{ addressId, deliveryMethod }` (`STANDARD` | `EXPRESS`)
  - Response (`201 Created`): `{ orderId, orderNumber, status: "PENDING_PAYMENT", subtotalAmount, deliveryFee, totalAmount, paymentExpiresAt, items: [...] }`
- `GET /`: -> `200 OK` `Page<OrderSummaryResponse>`
- `GET /{orderId}`: -> `200 OK` `OrderDetailResponse`
- `POST /{orderId}/cancel`: `{ reason }` -> `200 OK` `{ orderId, status: "CANCELLED" }`
- `PATCH /{orderId}/status` (`ADMIN`): `{ status }` -> `200 OK`

### 3.7 Delivery Service (`/api/v1/delivery`)
- `POST /quote`: `{ postalCode, country, orderSubtotal, deliveryMethod }` -> `200 OK` `{ serviceable, deliveryMethod, fee, estimatedMinDays, estimatedMaxDays }`
- `GET /zones`: -> `200 OK` `[DeliveryZoneResponse]`
- `POST /zones` (`ADMIN`): `{ name, postalCodePrefix, country, serviceable, baseFee, freeShippingThreshold }` -> `201 Created`
- `GET /shipments/order/{orderId}`: -> `200 OK` `ShipmentResponse`
- `PATCH /shipments/{shipmentId}/status` (`ADMIN`): `{ status }` -> `200 OK`

### 3.8 Notification Service (`/api/v1/notifications`)
- `GET /me`: -> `200 OK` `Page<NotificationResponse>`
- `PATCH /{notificationId}/read`: -> `200 OK`
- `GET /` (`ADMIN`): -> `200 OK` `Page<NotificationResponse>`
