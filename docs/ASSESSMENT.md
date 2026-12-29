# Repository Assessment (`Prompt 1`)

**Assessment Date:** 2026-12-18  
**Repository:** `c:\Users\rahul\Downloads\E-Commerce App`  
**Spec File Check:** `docs/requirements/admin-customer-spec.md` **was not found** in the repository at assessment time (see Section 11).

---

## 1. Backend Framework, Version & Module Structure
- **Framework:** Spring Boot `4.2.0` (`spring-boot-starter-parent`), Spring Cloud `2026.0.0` (`spring-cloud-dependencies`), Java `25` (`maven.compiler.release: 25`), JJWT `0.12.6`, SpringDoc OpenAPI `3.2.0` (`backend/pom.xml`).
- **9 Independent Microservice Modules:**
  1. `api-gateway` (`:8080`)
  2. `auth-service` (`:8081`)
  3. `customer-service` (`:8082`)
  4. `product-catalog-service` (`:8083`)
  5. `inventory-service` (`:8084`)
  6. `cart-service` (`:8085`)
  7. `order-service` (`:8086`)
  8. `notification-service` (`:8087`)
  9. `delivery-service` (`:8088`)

---

## 2. Frontend Framework, Router, State & Styling (`frontend/package.json`)
- **UI & Language:** React `^19.0.0`, TypeScript `^5.7.2`, Vite `^6.0.0` (`@vitejs/plugin-react` `^4.3.4`)
- **Routing:** `react-router-dom` `^7.1.0`
- **Data Fetching & State:** `@tanstack/react-query` `^5.62.0`, `axios` `^1.7.9`, React Context (`AuthContext`, `ToastContext`)
- **Styling:** Tailwind CSS `^4.0.0` (`@tailwindcss/vite`)
- **Testing:** Vitest `^2.1.8`, `@testing-library/react` `^16.1.0`, `@testing-library/jest-dom` `^6.6.3`, `jsdom` `^25.0.1`

---

## 3. Database, ORM, Migration Tool & Existing Migrations
- **Databases:** PostgreSQL 17 (`postgres:17-alpine`, 7 isolated DBs) + Redis 7 (`redis:7-alpine` for `cart-service` & `api-gateway` rate limiting).
- **ORM:** Spring Data JPA / Hibernate (`spring-jpa.hibernate.ddl-auto: validate`).
- **Migration Tool:** Flyway (`spring-boot-starter-flyway`, `flyway-database-postgresql`).
- **Existing Migrations (7 files; `api-gateway` and `cart-service` have no SQL DB):**
  1. `backend/auth-service/src/main/resources/db/migration/V1__init_auth_schema.sql`
  2. `backend/customer-service/src/main/resources/db/migration/V1__init_customer_schema.sql`
  3. `backend/product-catalog-service/src/main/resources/db/migration/V1__init_product_schema.sql`
  4. `backend/inventory-service/src/main/resources/db/migration/V1__init_inventory_schema.sql`
  5. `backend/order-service/src/main/resources/db/migration/V1__init_order_schema.sql`
  6. `backend/delivery-service/src/main/resources/db/migration/V1__init_delivery_schema.sql`
  7. `backend/notification-service/src/main/resources/db/migration/V1__init_notification_schema.sql`

---

## 4. Authentication
- **Password Hashing:** `BCryptPasswordEncoder(12)` (`auth-service/.../SecurityConfig.java`).
- **Access Token:** RS256 signed JWT (`JwtService.java`), claims: `sub` (userId UUID), `email`, `roles` (`ROLE_CUSTOMER` / `ROLE_ADMIN`), `iss` (`ecommerce-auth-service`), `iat`, `exp` (900s). Signed with 2048-bit RSA key (`RsaKeyProvider.java`, ephemeral if `JWT_RSA_*` env vars are unset).
- **JWKS:** Published at `GET /.well-known/jwks.json` and `/api/v1/auth/.well-known/jwks.json`, cached by `api-gateway` (`JwksKeyLocator.java`).
- **Refresh Token:** 48-byte `SecureRandom` opaque token stored as SHA-256 hex hash in `auth_db.refresh_tokens` (604800s TTL), with rotation (`replaced_by_token_hash`) and reuse detection.
- **Role & User Storage:** `auth_db.users`, `auth_db.roles`, `auth_db.user_roles`.
- **Frontend Auth State:** Access token kept in-memory (`inMemoryAccessToken` in `frontend/src/api/client.ts`); refresh token in `sessionStorage` (`ecom_refresh_token`); user info in `AuthContext`.

---

## 5. Existing Entities / Tables
- **`auth_db`:** `roles`, `users`, `user_roles` (M:N), `refresh_tokens` (FK -> `users`).
- **`customer_db`:** `customers`, `customer_addresses` (FK -> `customers`).
- **`product_db`:** `categories` (self-FK `parent_id`), `products` (FK -> `categories`), `product_images` (FK -> `products`).
- **`inventory_db`:** `inventory` (`product_id` PK, `total_quantity`, `reserved_quantity`, `low_stock_threshold`, `version`), `stock_reservations` (`order_id` UNIQUE, `status`, `expires_at`), `stock_reservation_items` (FK -> `stock_reservations`, `inventory`), `inventory_audits`, `outbox_events`.
- **`order_db`:** `orders` (`idempotency_key` UNIQUE, `status`, `subtotal_amount`, `delivery_fee`, `total_amount`, `version`, `payment_expires_at`), `order_items` (FK -> `orders`), `order_status_history` (FK -> `orders`), `order_reservation_references` (UNIQUE FK -> `orders`), `outbox_events`.
- **`delivery_db`:** `delivery_zones`, `serviceable_postal_codes` (FK -> `delivery_zones`), `delivery_methods`, `delivery_fee_rules` (FK -> `delivery_zones`, `delivery_methods`), `delivery_quotes`.
- **`notification_db`:** `notification_templates`, `notifications`, `notification_delivery_attempts` (FK -> `notifications`), `processed_events`.
- **Redis (`cart-service`):** Key `cart:{customerId}` (7-day TTL), JSON `StoredCart` with `Map<productId, StoredCartItem>`.

---

## 6. Existing API Endpoints (Summary via API Gateway `:8080`)
- **`auth-service`:** `POST /api/v1/auth/register|login|refresh` (Public), `GET /.well-known/jwks.json` (Public), `POST /api/v1/auth/logout`, `GET /api/v1/auth/me` (Authenticated), `PUT /api/v1/auth/users/{userId}/roles`, `PATCH /api/v1/auth/users/{userId}/status` (`ADMIN`).
- **`customer-service`:** `POST/GET/PUT /api/v1/customers/me`, `PUT /api/v1/customers/me/contact`, `GET/POST /api/v1/customers/me/addresses`, `PUT/DELETE /api/v1/customers/me/addresses/{id}`, `PATCH /api/v1/customers/me/addresses/{id}/default` (Authenticated); `GET /api/v1/customers`, `GET /api/v1/customers/{id}`, `PATCH /api/v1/customers/{id}/status` (`ADMIN`/`INTERNAL`).
- **`product-catalog-service`:** `GET /api/v1/products`, `GET /api/v1/products/{id}`, `GET /api/v1/categories` (Public); `POST/PUT/DELETE /api/v1/products/**`, `PATCH /api/v1/products/{id}/activate|deactivate`, `POST/PUT/DELETE /api/v1/categories/**` (`ADMIN`); `POST /api/v1/products/batch` (Internal only, denied at Gateway).
- **`inventory-service`:** `GET /api/v1/inventory/{productId}`, `GET /api/v1/inventory/availability` (Public); `POST /api/v1/inventory`, `PUT /api/v1/inventory/{id}`, `POST /api/v1/inventory/{id}/add|reduce`, `GET /api/v1/inventory/{id}/audits` (`ADMIN`); `/api/v1/inventory/reservations/**` (Internal only, denied at Gateway).
- **`cart-service`:** `GET/DELETE /api/v1/cart`, `POST /api/v1/cart/items`, `PUT/DELETE /api/v1/cart/items/{productId}` (Authenticated); `/api/v1/cart/internal/**` (Internal only, denied at Gateway).
- **`delivery-service`:** `GET /api/v1/delivery/serviceability` (Authenticated at Gateway), `POST /api/v1/delivery/quote` (Public at Gateway); `zones`, `postal-codes`, `methods`, `fee-rules` (`ADMIN`).
- **`order-service`:** `POST /api/v1/orders/checkout` (requires `Idempotency-Key`), `GET /api/v1/orders`, `GET /api/v1/orders/{orderId}`, `GET /api/v1/orders/number/{orderNumber}`, `POST /api/v1/orders/{orderId}/cancel` (Owner or `ADMIN`).
- **`notification-service`:** `GET /api/v1/notifications/me`, `PATCH /api/v1/notifications/{id}/read` (Authenticated); `GET /api/v1/notifications`, `POST /api/v1/notifications/{id}/retry` (`ADMIN`).

---

## 7. Docker Services, Ports, Env Vars & Commands
- **Infrastructure (`infra` & `full` profiles):** `postgres` (`127.0.0.1:5432:5432`), `redis` (`127.0.0.1:6380:6379`), `rabbitmq` (`127.0.0.1:5672:5672`, `127.0.0.1:15672:15672`), `mailpit` (`127.0.0.1:8025:8025`).
- **Application (`full` profile):** All 9 backend services + `api-gateway` (`127.0.0.1:8080:8080`) + `frontend` (`127.0.0.1:3000:80`).
- **Env Vars (`.env.example`):** DB credentials (`*_DB_USER`, `*_DB_PASSWORD`), `REDIS_PASSWORD`, `RABBITMQ_USER/PASSWORD`, `INTERNAL_SERVICE_SECRET`, `JWT_ACCESS_EXPIRATION_SECONDS`, `JWT_REFRESH_EXPIRATION_SECONDS`, `FRONTEND_ORIGIN`, `VITE_API_BASE_URL`, `JAVA_TOOL_OPTIONS`.

---

## 8. Existing UI Pages & Shared Components (`frontend/src/`)
- **Customer/Public Pages:** `HomePage.tsx` (`/`), `ProductDetailPage.tsx`, `LoginPage.tsx`, `RegisterPage.tsx`, `CartPage.tsx`, `CheckoutPage.tsx`, `OrdersPage.tsx`, `OrderDetailPage.tsx`, `OrderConfirmationPage.tsx`, `ProfilePage.tsx`, `NotificationsPage.tsx`.
- **Admin Pages:** `AdminLayout.tsx`, `AdminDashboardPage.tsx`, `AdminCatalogPage.tsx`, `AdminInventoryPage.tsx`, `AdminCustomersOrdersPage.tsx`, `AdminDeliveryPage.tsx`.
- **Shared Components/Context:** `Layout.tsx`, `ProtectedRoute.tsx`, `ConfirmDialog.tsx`, `AuthContext.tsx`, `ToastContext.tsx`.

---

## 9. Existing Product, Cart, Order, Stock Logic & Hardcoded Frontend Data
- **Stock & Reservations:** `InventoryService` computes `available = total - reserved`, sorts `productId`s, and uses `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) + `@Version`.
- **Cart:** `CartService` refreshes prices and active flags from `product-catalog-service` batch API on `getCart()`.
- **Order Checkout:** 14-step Saga in `OrderService` (`PENDING_INVENTORY` -> `PENDING_PAYMENT`, or `OUT_OF_STOCK` / compensating release), transactional outbox (`outbox_events`), idempotency key, 15-minute `OrderExpiryScheduler`.
- **Hardcoded/Static Frontend Data Found:**
  - `frontend/src/components/Layout.tsx`: `"Deliver to 560001"` (line 47), `"Welcome to worldwide MegaMart!"` (line 40), static contact phone/WhatsApp (`+1 202-918-2132`), static App Store / Google Play badges.
  - `frontend/src/pages/HomePage.tsx`: `HERO_SLIDES` array (3 static promotional banner slides).
  - `frontend/src/pages/CheckoutPage.tsx`: `deliveryMethodCode` defaults to `'STANDARD'` (line 10).

---

## 10. Test Setup & Current Run Results
- **Backend:** JUnit 5, Mockito, Spring Security Test, Testcontainers (`postgres:17-alpine`, `redis:7-alpine`, `rabbitmq:4-management-alpine`).  
  - Executed `.\mvnw.cmd test` in `backend/`: **`BUILD SUCCESS` (`12m06s`), all 9 modules passed (`0` failures, `0` errors, `0` skipped)**.
- **Frontend:** Vitest + React Testing Library + jsdom (`frontend/src/test/App.test.tsx`).  
  - Executed `npm test -- --run` & `npm run build` in `frontend/`: **`5/5` tests passed**, `tsc -b && vite build` succeeded.

---

## 11. Gap Analysis
> **Blocked on missing file:** `docs/requirements/admin-customer-spec.md` does **not** exist in the repository (`c:\Users\rahul\Downloads\E-Commerce App\docs\requirements\admin-customer-spec.md`). Therefore, sections 1–27 of that external spec could not be verified line-by-line.

Observed baseline against the core & location-inventory requirements mentioned in Prompt 1:
- **Core Auth, Catalog, Cart, Checkout (`PENDING_PAYMENT`), Delivery Zones/Postal Codes/Fees, Notifications:** **Exists** across the 9 services and React frontend.
- **Location-Specific Product Availability & Per-Location Stock (`product_location`):** **Missing** — `inventory` is currently global per `product_id`, while `delivery_zones` / `serviceable_postal_codes` only model delivery serviceability/fees.
- **Design System (`docs/DESIGN_SYSTEM.md`), `docs/IMPLEMENTATION_LOG.md`, Light/Dark theme tokens:** **Missing** (no `DESIGN_SYSTEM.md` or `IMPLEMENTATION_LOG.md` yet).
- **Dynamic Header Delivery Location Selector:** **Missing** (`Layout.tsx` currently displays static `"Deliver to 560001"`).

---

## 12. Proposed Data Model (Reusing Existing Tables)
- **Reuse existing tables** in `auth_db`, `customer_db`, `product_db`, `order_db`, `delivery_db`, `notification_db`.
- **In `inventory_db` (new migration `V2__add_product_location_inventory.sql`):**
  - Add `product_location` table:
    - `id UUID PRIMARY KEY` (or composite PK `(product_id, location_id)`)
    - `product_id UUID NOT NULL`
    - `location_id UUID NOT NULL` (references `delivery_db.delivery_zones.id` logically; **no cross-DB FK**)
    - `enabled BOOLEAN NOT NULL DEFAULT TRUE`
    - `total_quantity INT NOT NULL CHECK (total_quantity >= 0)`
    - `reserved_quantity INT NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0 AND reserved_quantity <= total_quantity)`
    - `low_stock_threshold INT NULL CHECK (low_stock_threshold IS NULL OR low_stock_threshold >= 0)`
    - `version BIGINT NOT NULL DEFAULT 0`
    - `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
    - `updated_by VARCHAR(150)`
    - `UNIQUE (product_id, location_id)`
    - Indexes: `idx_product_location_location_enabled (location_id, enabled)`, `idx_product_location_product (product_id)`
  - Add `location_id UUID NULL` to `stock_reservations` (new migration) so reservations track which location's stock was held/released.

---

## 13. Risks to Existing Data/Features & Mitigation
1. **Breaking existing global inventory/checkout flows:** Mitigate by keeping `inventory` intact or migrating via additive Flyway `V2__*.sql` migrations with nullable `location_id` fallback during transition, and keeping all existing 52 backend + 5 frontend tests passing.
2. **Overselling under concurrent location checkouts:** Mitigate by preserving `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) + `@Version` on `product_location` rows sorted by `(product_id, location_id)`.
3. **Cross-database coupling:** Mitigate by referencing `location_id` by UUID only (never cross-DB joins or FKs).

---

## 14. Exact Commands to Lint, Test, Build, and Run (Windows PowerShell)
```powershell
# Backend test suite (JUnit 5 + Mockito + Testcontainers; requires Docker running)
cd backend; .\mvnw.cmd test; cd ..

# Frontend lint/typecheck, unit tests, and production build
cd frontend; npx tsc -b --noEmit; npm test -- --run; npm run build; cd ..

# Full Docker stack (14 containers)
docker compose --profile full config -q
docker compose --profile full up -d --build --wait
docker compose --profile full ps
```

---

## Location Inventory Design Evaluation
**Proposed design:** Single `product_location(product_id, location_id, enabled, quantity, low_stock_threshold nullable, updated_at, updated_by)` with `UNIQUE(product_id, location_id)` and `CHECK(quantity >= 0)`.

**Verdict: Partially agree — keep a single table inside `inventory_db`, but split `quantity` into `total_quantity` + `reserved_quantity` (plus `version`).**
- **Why single table is better than separate `ProductLocationAvailability` + `Inventory` tables here:**
  - Inside `inventory-service`, combining `enabled` + stock counts in one `product_location` table avoids cross-table joins on every catalog/cart/checkout availability check and allows **one atomic `SELECT ... FOR UPDATE` row lock** when checking `enabled = true` and reserving stock.
- **Why `quantity` alone is NOT enough:**
  - Existing checkout holds stock during `PENDING_PAYMENT` (15-minute window) and releases it on `CANCELLED` / `EXPIRED`. Without `reserved_quantity` (`available = total_quantity - reserved_quantity`) and `@Version`, you lose reservation tracking and safe release/expiry.
- **Recommended status derivation (in one shared backend service):**
  - No row OR `enabled = false` → `NOT_AVAILABLE_IN_LOCATION`
  - `enabled = true` AND `(total_quantity - reserved_quantity) == 0` → `OUT_OF_STOCK`
  - `enabled = true` AND `0 < available <= COALESCE(low_stock_threshold, defaultThreshold)` → `LOW_STOCK`
  - `enabled = true` AND `available > threshold` → `IN_STOCK`

---

**STOPPED for your approval.** Please provide `docs/requirements/admin-customer-spec.md` if you want sections 1–27 mapped line-by-line, or confirm if you approve this assessment and proposed `product_location` data model to proceed to the next stage.
