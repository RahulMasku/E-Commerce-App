# blinkout — Complete System Documentation

> End-to-end architecture, microservices, data flows, frontend features, and Docker operations guide for the **blinkout** e-commerce platform.

---

## 1. System Overview & Architecture

**blinkout** is a Dockerized, microservices-based e-commerce platform built with **Java 25 + Spring Boot 4.2 + Spring Cloud**, **PostgreSQL**, **Redis**, **RabbitMQ**, **Mailpit**, and a **React + TypeScript + Vite + Tailwind CSS** frontend.

```mermaid
flowchart LR
  User["Browser (Customer / Admin)"] --> FE["Frontend (React + Nginx :3000)"]
  FE -->|REST /api/v1/*| GW["API Gateway (:8080)"]
  GW -->|Rate Limit| Redis[("Redis :6379")]
  GW -->|/auth/** + JWKS| Auth["Auth Service (:8081)"]
  GW -->|/customers/**| Cust["Customer Service (:8082)"]
  GW -->|/products/**, /categories/**| Cat["Product Catalog (:8083)"]
  GW -->|/inventory/**| Inv["Inventory Service (:8084)"]
  GW -->|/cart/**| Cart["Cart Service (:8085)"]
  GW -->|/orders/**| Ord["Order Service (:8086)"]
  GW -->|/notifications/**| Notif["Notification Service (:8087)"]
  GW -->|/delivery/**| Del["Delivery Service (:8088)"]

  Auth --> AuthDB[("auth_db")]
  Cust --> CustDB[("customer_db")]
  Cat --> ProdDB[("product_db")]
  Inv --> InvDB[("inventory_db")]
  Cart --> Redis
  Ord --> OrdDB[("order_db")]
  Del --> DelDB[("delivery_db")]
  Notif --> NotifDB[("notification_db")]

  Ord -->|Outbox Events| RMQ[["RabbitMQ (:5672)"]]
  RMQ -->|order.created / cancelled / expired| Notif
  Notif -->|SMTP :1025| Mailpit["Mailpit (:8025)"]
```

### Core Architectural Rules
- **Database per Service:** Each backend service owns its own PostgreSQL database (or Redis for Cart). No service reads or writes another service's database directly.
- **Synchronous REST (`INTERNAL_SERVICE_SECRET`):** Service-to-service calls (such as `order-service` calling `customer-service`, `cart-service`, `product-catalog-service`, `delivery-service`, and `inventory-service`) use internal REST endpoints protected by shared internal service credentials and JWT propagation.
- **Asynchronous Events (RabbitMQ):** Domain events (`customer.registered`, `order.created`, `order.cancelled`, `order.expired`) flow asynchronously through RabbitMQ so notification failures never roll back an order.
- **Payment Exclusion:** By design, payment processing is excluded. The final successful checkout state is **`PENDING_PAYMENT`**.

---

## 2. Services, Containers & Ports

| Component | Container Name | Internal Port | Host Port | Data Store | Responsibility |
|---|---|---|---|---|---|
| **Frontend** | `ecommerce-frontend` | `80` | `127.0.0.1:3000` | — | Customer store & Admin UI |
| **API Gateway** | `ecommerce-api-gateway` | `8080` | `127.0.0.1:8080` | Redis (rate limit) | Single entry point, JWT validation, routing, CORS, correlation IDs |
| **Auth Service** | `ecommerce-auth-service` | `8081` | Internal | `auth_db` | Registration, login, BCrypt, RSA JWTs, JWKS, refresh token rotation |
| **Customer Service** | `ecommerce-customer-service` | `8082` | Internal | `customer_db` | Customer profiles & delivery addresses |
| **Product Catalog** | `ecommerce-product-catalog-service` | `8083` | Internal | `product_db` | Categories, products, SKUs, prices, search, filtering |
| **Inventory Service** | `ecommerce-inventory-service` | `8084` | Internal | `inventory_db` | Stock levels, atomic batch reservations, release, audit logs |
| **Cart Service** | `ecommerce-cart-service` | `8085` | Internal | Redis | Customer cart storage with TTL & live catalog price lookup |
| **Order Service** | `ecommerce-order-service` | `8086` | Internal | `order_db` | Checkout saga, idempotency, outbox events, 15-min unpaid expiry |
| **Notification Service** | `ecommerce-notification-service` | `8087` | Internal | `notification_db` | RabbitMQ consumer, HTML email generation, Mailpit SMTP, read state |
| **Delivery Service** | `ecommerce-delivery-service` | `8088` | Internal | `delivery_db` | Zones, serviceable postal codes, delivery methods, fee rules, quotes |
| **PostgreSQL 17** | `ecommerce-postgres` | `5432` | `127.0.0.1:5432` | Volume `pgdata` | Hosts all 7 PostgreSQL databases |
| **Redis 7** | `ecommerce-redis` | `6379` | `127.0.0.1:6380` | Volume `redisdata` | Cart storage & gateway rate limiting |
| **RabbitMQ 4** | `ecommerce-rabbitmq` | `5672` | `127.0.0.1:5672` / `15672` | Volume `rabbitmqdata` | Async event broker + Management UI |
| **Mailpit** | `ecommerce-mailpit` | `1025` | `127.0.0.1:8025` | Volume `mailpitdata` | Local SMTP capture & web inbox |

---

## 3. End-to-End Functional Flows

### 3.1 Authentication & Security
1. **Register / Login:** Frontend posts to `/api/v1/auth/register` or `/api/v1/auth/login` via the API Gateway.
2. **RSA JWT & Refresh Rotation:** `auth-service` verifies BCrypt password hashes, issues a short-lived RSA-signed JWT access token (`CUSTOMER` or `ADMIN` role), and stores a **hashed** refresh token in `auth_db` (rotated on `/auth/refresh` and revoked on `/auth/logout`).
3. **Gateway Verification:** `api-gateway` fetches the public key from `http://auth-service:8081/.well-known/jwks.json`, validates signature, expiry, and issuer, and enforces route-level authorization before forwarding requests.

### 3.2 Product Browsing, Stock & Delivery Checks
- **Catalog:** `GET /api/v1/products` supports keyword search (`q`), `categoryId`, `brand`, `minPrice`, `maxPrice`, sorting (`price,asc`, `price,desc`, `createdAt,desc`), and pagination.
- **Stock:** Product pages call `GET /api/v1/inventory/{productId}`. Available quantity is strictly calculated server-side as `totalQuantity - reservedQuantity`.
- **Delivery Serviceability:** Checking a postal code calls `GET /api/v1/delivery/serviceability?postalCode=...&country=IN`. `delivery-service` checks `serviceable_postal_codes` → active `delivery_zones` → active `delivery_fee_rules` and `delivery_methods` in `delivery_db`.

### 3.3 Shopping Cart (Redis)
- Adding an item (`POST /api/v1/cart/items`) redirects to `/cart`.
- `cart-service` stores product IDs and quantities in Redis under the authenticated customer's ID.
- Frontend prices are never trusted—every cart read fetches authoritative product prices and active status from `product-catalog-service` and recalculates totals.
- Adding items to the cart **does not** reserve inventory.

### 3.4 Checkout Saga (`POST /api/v1/orders/checkout`)
```mermaid
sequenceDiagram
  actor User
  participant FE as Frontend
  participant Ord as Order Service
  participant Cust as Customer Service
  participant Cart as Cart Service
  participant Cat as Product Catalog
  participant Del as Delivery Service
  participant Inv as Inventory Service
  participant RMQ as RabbitMQ

  User->>FE: Place Order (with Idempotency-Key)
  FE->>Ord: POST /api/v1/orders/checkout
  Ord->>Cust: Validate customer & selected address
  Ord->>Cart: Fetch cart items
  Ord->>Cat: Validate active products & authoritative prices
  Ord->>Del: Generate delivery quote & fee
  Note over Ord: Create order in PENDING_INVENTORY
  Ord->>Inv: POST /api/v1/inventory/reservations (atomic batch)
  alt Stock unavailable
    Inv-->>Ord: Insufficient stock
    Note over Ord: Mark OUT_OF_STOCK (no partial reservation)
  else Stock reserved
    Inv-->>Ord: Reservation ID
    Note over Ord: Save item snapshots, mark PENDING_PAYMENT, write OutboxEvent
    Ord->>Cart: Clear customer cart
    Ord-->>FE: 201 Created (PENDING_PAYMENT)
    Ord->>RMQ: Publish order.created (via outbox)
  end
```

### 3.5 Notifications & Alerts
1. `order-service` publishes `order.created`, `order.cancelled`, and `order.expired` events to RabbitMQ via its transactional outbox.
2. `notification-service` consumes each event idempotently (`ProcessedEvent` prevents duplicate emails), renders an HTML email, sends it to **Mailpit** (`http://localhost:8025`), and persists `Notification` (including `htmlBody`, `referenceId`, `status`, and `isRead`) in `notification_db`.
3. In the frontend, the **Alerts** bell icon in the header polls unread notifications (`!isRead`) and displays a live badge count. Clicking any notification on `/notifications` opens a modal with the rendered HTML email and a **View Order Details →** link, while automatically marking it as read.

### 3.6 Cancellation & Unpaid Order Expiry
- **Manual Cancel:** `POST /api/v1/orders/{orderId}/cancel` transitions an unpaid order to `CANCELLED`, releases the inventory reservation in `inventory-service` (idempotently), and publishes `order.cancelled`.
- **Automatic Expiry:** A scheduled task in `order-service` finds `PENDING_PAYMENT` orders past their 15-minute `paymentExpiresAt` window, releases their stock reservations, marks them `EXPIRED`, appends `OrderStatusHistory`, and publishes `order.expired`.

---

## 4. Frontend (**blinkout**) Features

- **Liquid Glass Theme (`#051F20` – `#DAF1DE`):**
  - Supports **Light** and **Dark** themes via `[data-theme="dark"]` paired with Tailwind v4 `@custom-variant dark`.
  - Hovering banners or promo cards triggers `.liquid-hover-glow` (luminous emerald/mint aura and glass border).
- **Storefront Views (`/`):**
  - **Home (`/`):** Compact rotating editorial banner cycling every **5 seconds** across 4 palette-themed slides (*Curated Collection*, *Trending Now*, *Fresh Drops*, *Smart Savings*) with `5s` progress shifting dots, followed by a 4-card *Featured Highlights* strip and the full product catalog grid.
  - **Top Deals (`/?view=deals`):** Single rotating trending spotlight banner cycling every `5s` across top products, plus the deals grid below.
  - **New Arrivals (`/?view=new`)**, **Best Value (`/?view=best-value`)**, and **All Products (`/?view=all`)**.
- **Customer Account (`/profile`):**
  - Shows clean **filled summaries** for Customer Profile and Saved Delivery Addresses when already populated, and reveals the labeled edit/add form (`HOME / WORK / OTHER` pill selector, *Use Profile Name & Phone* shortcut, *Set as default* checkbox) when required or requested.
- **Admin Dashboard (`/admin`):**
  - Role-gated (`ADMIN` only) routes for `/admin` (overview), `/admin/catalog` (categories & products), `/admin/inventory` (stock levels), `/admin/orders` (customers & orders), and `/admin/delivery` (zones, postal codes, methods, fee rules).

---

## 5. Windows PowerShell Operations Reference

Run all commands from `c:\Users\rahul\Downloads\E-Commerce App`:

### Start Full Stack (Infrastructure + All 9 Microservices + Frontend)
```powershell
docker compose --profile full up --build -d
```

### Start Infrastructure Only (PostgreSQL, Redis, RabbitMQ, Mailpit)
```powershell
docker compose --profile infra up -d
```

### Check Container Status & Logs
```powershell
docker compose ps
docker compose logs -f api-gateway
docker compose logs -f order-service
```

### Rebuild a Single Service (e.g., Frontend or Notification Service)
```powershell
docker compose --profile full up -d --build --wait frontend
```

### Run Frontend Checks Locally
```powershell
Set-Location ".\frontend"
npx tsc -b --noEmit
npm test -- --run
npm run build
```

### Safe Stop (Preserves All Database & Broker Volumes)
> Never use `docker compose down -v` unless you intentionally want to wipe all databases.
```powershell
docker compose --profile full stop
```

### Local Dashboards
- **Storefront & Admin UI:** http://localhost:3000
- **API Gateway:** http://localhost:8080/actuator/health
- **Mailpit Email Inbox:** http://localhost:8025
- **RabbitMQ Management UI:** http://localhost:15672
