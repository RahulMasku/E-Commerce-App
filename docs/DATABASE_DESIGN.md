# Database Design

## 1. Database-per-Service Ownership Matrix

Each microservice owns its data exclusively. **No service may connect to, query, or join tables in another service's database.**

| Service | Data Store | Database / Namespace | Dedicated DB User | Migration Tool |
|---|---|---|---|---|
| **API Gateway** | None | — | — | — |
| **Auth Service** | PostgreSQL | `auth_db` | `auth_user` | Flyway |
| **Customer Service** | PostgreSQL | `customer_db` | `customer_user` | Flyway |
| **Product Catalog Service** | PostgreSQL + Redis | `product_db` + `product:*` | `product_user` | Flyway |
| **Inventory Service** | PostgreSQL | `inventory_db` | `inventory_user` | Flyway |
| **Cart Service** | Redis | `cart:{userId}` | Redis ACL / Auth | N/A (TTL) |
| **Order Service** | PostgreSQL | `order_db` | `order_user` | Flyway |
| **Notification Service** | PostgreSQL | `notification_db` | `notification_user` | Flyway |
| **Delivery Service** | PostgreSQL | `delivery_db` | `delivery_user` | Flyway |

---

## 2. PostgreSQL Schemas

### 2.1 `auth_db` (Auth Service)

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned_to
    users ||--o{ refresh_tokens : owns
```

- **`users`**: `id` (UUID PK), `email` (VARCHAR(255) UNIQUE NOT NULL), `password_hash` (VARCHAR(255) NOT NULL), `enabled` (BOOLEAN DEFAULT TRUE), `created_at` (TIMESTAMPTZ), `updated_at` (TIMESTAMPTZ).
- **`roles`**: `id` (SMALLINT PK), `name` (VARCHAR(50) UNIQUE NOT NULL — `ROLE_CUSTOMER`, `ROLE_ADMIN`).
- **`user_roles`**: `user_id` (UUID FK -> `users.id`), `role_id` (SMALLINT FK -> `roles.id`), composite PK `(user_id, role_id)`.
- **`refresh_tokens`**: `id` (UUID PK), `user_id` (UUID FK -> `users.id`), `token_hash` (VARCHAR(255) UNIQUE NOT NULL), `expires_at` (TIMESTAMPTZ NOT NULL), `revoked` (BOOLEAN DEFAULT FALSE), `created_at` (TIMESTAMPTZ).
- **`outbox_events`**: `id` (UUID PK), `aggregate_type`, `aggregate_id`, `event_type`, `payload` (JSONB), `status` (`PENDING`, `SENT`, `FAILED`), `created_at`, `published_at`.

### 2.2 `customer_db` (Customer Service)

- **`customers`**: `id` (UUID PK — matches `auth_db.users.id`), `email` (VARCHAR(255) UNIQUE NOT NULL), `full_name` (VARCHAR(150)), `phone` (VARCHAR(30)), `created_at` (TIMESTAMPTZ), `updated_at` (TIMESTAMPTZ).
- **`customer_addresses`**: `id` (UUID PK), `customer_id` (UUID FK -> `customers.id`), `label` (VARCHAR(50) — e.g. `Home`, `Work`), `recipient_name` (VARCHAR(150) NOT NULL), `line1` (VARCHAR(255) NOT NULL), `line2` (VARCHAR(255)), `city` (VARCHAR(100) NOT NULL), `state` (VARCHAR(100) NOT NULL), `postal_code` (VARCHAR(20) NOT NULL), `country` (VARCHAR(2) NOT NULL DEFAULT `'IN'`), `is_default` (BOOLEAN DEFAULT FALSE), `created_at`, `updated_at`.
  - Index on `(customer_id, is_default)`.

### 2.3 `product_db` (Product Catalog Service)

- **`categories`**: `id` (UUID PK), `name` (VARCHAR(120) NOT NULL), `slug` (VARCHAR(140) UNIQUE NOT NULL), `description` (TEXT), `parent_id` (UUID NULL FK -> `categories.id`), `created_at`.
- **`products`**: `id` (UUID PK), `sku` (VARCHAR(64) UNIQUE NOT NULL), `name` (VARCHAR(200) NOT NULL), `slug` (VARCHAR(220) UNIQUE NOT NULL), `description` (TEXT), `price` (NUMERIC(12,2) NOT NULL CHECK `price >= 0`), `currency` (VARCHAR(3) NOT NULL DEFAULT `'INR'`), `category_id` (UUID FK -> `categories.id`), `image_url` (VARCHAR(500)), `active` (BOOLEAN DEFAULT TRUE), `created_at`, `updated_at`.
  - Indexes on `(category_id, active)`, `name`.

### 2.4 `inventory_db` (Inventory Service)

```mermaid
erDiagram
    inventory_items ||--o{ stock_reservations : reserves
```

- **`inventory_items`**: `product_id` (UUID PK), `available_quantity` (INT NOT NULL CHECK `available_quantity >= 0`), `reserved_quantity` (INT NOT NULL CHECK `reserved_quantity >= 0`), `version` (BIGINT NOT NULL DEFAULT 0 — JPA `@Version` optimistic lock), `updated_at` (TIMESTAMPTZ).
- **`stock_reservations`**: `id` (UUID PK), `order_id` (UUID NOT NULL), `product_id` (UUID NOT NULL FK -> `inventory_items.product_id`), `quantity` (INT NOT NULL CHECK `quantity > 0`), `status` (`RESERVED`, `CONFIRMED`, `RELEASED`, `EXPIRED`), `expires_at` (TIMESTAMPTZ NOT NULL), `created_at`, `updated_at`.
  - Unique constraint on `(order_id, product_id)` for idempotent reservations.
- **`outbox_events`**: Standard outbox table (`id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload` JSONB, `status`, `created_at`, `published_at`).
- **`processed_events`**: `event_id` (UUID PK), `event_type` (VARCHAR(100)), `processed_at` (TIMESTAMPTZ) — prevents duplicate RabbitMQ consumer execution.

### 2.5 `order_db` (Order Service)

```mermaid
erDiagram
    orders ||--|{ order_items : contains
    orders ||--o| idempotency_records : guarded_by
```

- **`orders`**: `id` (UUID PK), `order_number` (VARCHAR(32) UNIQUE NOT NULL), `customer_id` (UUID NOT NULL), `shipping_address_snapshot` (JSONB NOT NULL), `delivery_method` (VARCHAR(50) NOT NULL), `delivery_fee` (NUMERIC(12,2) NOT NULL), `subtotal_amount` (NUMERIC(12,2) NOT NULL), `total_amount` (NUMERIC(12,2) NOT NULL), `currency` (VARCHAR(3) NOT NULL DEFAULT `'INR'`), `status` (`PENDING_PAYMENT`, `CONFIRMED`, `PROCESSING`, `SHIPPED`, `DELIVERED`, `CANCELLED`, `EXPIRED`), `payment_expires_at` (TIMESTAMPTZ NOT NULL), `created_at`, `updated_at`.
  - Index on `(customer_id, created_at DESC)`, `(status, payment_expires_at)` for expiration polling.
- **`order_items`**: `id` (UUID PK), `order_id` (UUID FK -> `orders.id`), `product_id` (UUID NOT NULL), `product_name` (VARCHAR(200) NOT NULL), `sku` (VARCHAR(64) NOT NULL), `unit_price` (NUMERIC(12,2) NOT NULL), `quantity` (INT NOT NULL CHECK `quantity > 0`), `line_total` (NUMERIC(12,2) NOT NULL).
- **`idempotency_records`**: `idempotency_key` (VARCHAR(128) PK), `customer_id` (UUID NOT NULL), `request_hash` (VARCHAR(64) NOT NULL), `order_id` (UUID NULL), `response_status` (INT NOT NULL), `response_body` (JSONB NOT NULL), `created_at` (TIMESTAMPTZ), `expires_at` (TIMESTAMPTZ).
- **`outbox_events`**: Standard outbox table (`id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload` JSONB, `status`, `created_at`, `published_at`).

### 2.6 `delivery_db` (Delivery Service)

- **`delivery_zones`**: `id` (UUID PK), `name` (VARCHAR(100) NOT NULL), `postal_code_prefix` (VARCHAR(16) NOT NULL), `country` (VARCHAR(2) NOT NULL DEFAULT `'IN'`), `serviceable` (BOOLEAN DEFAULT TRUE), `base_fee` (NUMERIC(12,2) NOT NULL), `free_shipping_threshold` (NUMERIC(12,2)), `created_at`, `updated_at`.
  - Unique index on `(country, postal_code_prefix)`.
- **`delivery_methods`**: `id` (UUID PK), `code` (VARCHAR(30) UNIQUE NOT NULL — `STANDARD`, `EXPRESS`), `display_name` (VARCHAR(100) NOT NULL), `fee_multiplier` (NUMERIC(5,2) NOT NULL DEFAULT 1.00), `estimated_min_days` (INT NOT NULL), `estimated_max_days` (INT NOT NULL), `active` (BOOLEAN DEFAULT TRUE).
- **`shipments`**: `id` (UUID PK), `order_id` (UUID UNIQUE NOT NULL), `customer_id` (UUID NOT NULL), `tracking_number` (VARCHAR(64) UNIQUE NOT NULL), `delivery_method` (VARCHAR(30) NOT NULL), `shipping_address_snapshot` (JSONB NOT NULL), `status` (`PENDING_DISPATCH`, `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `CANCELLED`), `created_at`, `updated_at`.
- **`outbox_events`** & **`processed_events`**: Standard outbox and consumer deduplication tables.

### 2.7 `notification_db` (Notification Service)

- **`notifications`**: `id` (UUID PK), `customer_id` (UUID NOT NULL), `channel` (`EMAIL`, `IN_APP`), `event_type` (VARCHAR(100) NOT NULL), `reference_id` (UUID NULL — e.g. `orderId`), `title` (VARCHAR(200) NOT NULL), `message` (TEXT NOT NULL), `status` (`SENT`, `FAILED`), `is_read` (BOOLEAN DEFAULT FALSE), `created_at` (TIMESTAMPTZ).
  - Index on `(customer_id, created_at DESC)`.
- **`processed_events`**: `event_id` (UUID PK), `event_type` (VARCHAR(100)), `processed_at` (TIMESTAMPTZ).

---

## 3. Redis Data Structures

- **Cart Service (`cart:{userId}`):**
  - Stored as JSON or Redis Hash with fields: `items` (`productId -> {productId, name, sku, unitPrice, quantity, imageUrl}`), `updatedAt`.
  - Sliding TTL: **7 days** (`604800` seconds), refreshed on every cart mutation.
- **Product Catalog Cache (`product:{productId}`):**
  - JSON representation of `ProductResponse`, TTL **10 minutes** (`600` seconds). Evicted immediately on admin `PUT` / `DELETE`.
