# Communication Flow, Saga & Reliability Patterns

## 1. Synchronous vs. Asynchronous Boundaries

- **Synchronous (`RestClient`):** Used only where immediate user-facing validation or data retrieval is required:
  - `Cart Service` -> `Product Catalog Service` (product details & price snapshot)
  - `Order Service` -> `Customer Service`, `Product Catalog Service`, `Cart Service`, `Delivery Service`, `Inventory Service` during checkout.
  - All `RestClient` calls enforce connect/read timeouts (e.g., 2s connect, 5s read) and propagate `X-Correlation-Id` and internal service/user context headers.
- **Asynchronous (RabbitMQ Topic Exchange `ecommerce.events`):** Used for all post-commit state propagation, compensating actions, shipment creation, and notifications.

---

## 2. Checkout Orchestration Saga (Order Service)

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant GW as API Gateway
    participant Order as Order Service
    participant Cust as Customer Service
    participant Cart as Cart Service
    participant Prod as Product Catalog
    participant Deliv as Delivery Service
    participant Inv as Inventory Service
    participant MQ as RabbitMQ
    participant Notif as Notification Service

    Customer->>GW: POST /api/v1/orders/checkout (Idempotency-Key)
    GW->>Order: Forward with X-User-Id, X-User-Roles
    Order->>Order: Check idempotency_records (return cached if match)

    Order->>Cust: GET /api/v1/customers/{id}/addresses/{addressId}
    Cust-->>Order: 200 OK (Validated Address)

    Order->>Cart: GET /api/v1/cart (for X-User-Id)
    Cart-->>Order: 200 OK (Cart items; fail 400 if empty)

    Order->>Prod: POST /api/v1/products/batch
    Prod-->>Order: 200 OK (Authoritative prices & active flags)

    Order->>Deliv: POST /api/v1/delivery/quote
    Deliv-->>Order: 200 OK (Serviceable=true, deliveryFee)

    Order->>Inv: POST /api/v1/inventory/reservations (orderId, items, expiresAt)
    alt Insufficient Stock (409)
        Inv-->>Order: 409 Conflict
        Order-->>Customer: 409 Out of Stock (no order created)
    else Stock Reserved (201)
        Inv-->>Order: 201 Created
        Order->>Order: TX: Save Order (PENDING_PAYMENT) + Outbox(order.created) + IdempotencyRecord
        Order->>Cart: DELETE /api/v1/cart (best-effort; logged if fails)
        Order-->>Customer: 201 Created (status: PENDING_PAYMENT)
    end

    Order->>MQ: Outbox Poller publishes order.created
    MQ->>Notif: Consume order.created -> Save & send notification
```

> **Compensating Rollback:** If `Order Service` fails to persist locally *after* `Inventory Service` returns `201 Created`, `Order Service` immediately calls `POST /api/v1/inventory/reservations/{orderId}/release` in a `catch` block so stock is never leaked.

---

## 3. Unpaid Order Expiration Flow

Because payment processing is excluded, orders remain in `PENDING_PAYMENT` until either:
1. An admin/external trigger confirms them (`CONFIRMED`),
2. The customer cancels them (`CANCELLED`), or
3. They expire (`EXPIRED`) after `payment_expires_at` (default: **15 minutes**).

```mermaid
sequenceDiagram
    autonumber
    participant Sched as Order Expiration Scheduler
    participant OrderDB as order_db
    participant MQ as RabbitMQ
    participant Inv as Inventory Service
    participant Notif as Notification Service

    loop Every 60 seconds
        Sched->>OrderDB: Find orders WHERE status='PENDING_PAYMENT' AND payment_expires_at < NOW()
        OrderDB-->>Sched: Expired order batch
        Sched->>OrderDB: TX: Update status='EXPIRED' + Insert Outbox(order.expired)
    end

    Sched->>MQ: Outbox Poller publishes order.expired
    MQ->>Inv: Consume order.expired (dedup via processed_events)
    Inv->>Inv: Release reserved_quantity -> available_quantity
    MQ->>Notif: Consume order.expired -> Notify customer
```

---

## 4. Transactional Outbox & Consumer Idempotency

- **Why Outbox?** Avoids dual-write inconsistency between PostgreSQL commits and RabbitMQ publishes.
- **How it works:**
  1. Business entity change (`orders`, `shipments`, `users`, `stock_reservations`) and `outbox_events` row are committed in **one local ACID transaction**.
  2. A background `@Scheduled` poller (every 2 seconds) reads `status = 'PENDING'` rows (`FOR UPDATE SKIP LOCKED`), publishes to `ecommerce.events`, and marks them `SENT`.
  3. Consumers (`Inventory`, `Delivery`, `Notification`, `Customer`) record `event_id` in `processed_events` inside their local transaction so duplicate RabbitMQ deliveries are safely ignored.

---

## 5. RabbitMQ Topology

- **Exchange:** `ecommerce.events` (`topic`, durable)
- **Dead-Letter Exchange:** `ecommerce.dlx` (`topic`, durable)

| Routing Key | Publisher | Consumer Queue(s) |
|---|---|---|
| `auth.user.registered` | Auth Service | `customer.user.registered.q`, `notification.events.q` |
| `order.created` | Order Service | `notification.events.q` |
| `order.cancelled` | Order Service | `inventory.order.events.q`, `notification.events.q` |
| `order.expired` | Order Service | `inventory.order.events.q`, `notification.events.q` |
| `order.confirmed` | Order Service | `delivery.order.confirmed.q`, `notification.events.q` |
| `delivery.shipment.updated` | Delivery Service | `order.shipment.events.q`, `notification.events.q` |

---

## 6. Idempotency for Order Creation

1. Client sends `POST /api/v1/orders/checkout` with `Idempotency-Key: <UUID>`.
2. `Order Service` computes SHA-256 of `(customerId + addressId + deliveryMethod)`.
3. If `idempotency_records` has an unexpired record for `idempotency_key`:
   - Same `request_hash` -> immediately return stored `response_status` and `response_body` (`201 Created`).
   - Different `request_hash` -> return `409 Conflict` (`Idempotency key reused with different payload`).
4. Otherwise execute checkout Saga and persist `idempotency_records` in the same transaction as `orders`.

---

## 7. Frontend Architecture (Customer & Admin UIs)

- **Customer Interface:**
  - Product catalog browsing, search, category filters, and product detail view (with live stock badge).
  - Shopping cart drawer/page backed by Cart Service.
  - Address book management (Customer Service) + live Delivery Quote check (Delivery Service).
  - Checkout page generating a per-attempt `Idempotency-Key` and displaying the resulting `PENDING_PAYMENT` order confirmation + countdown timer.
  - Order history, order detail + shipment tracking, and notification inbox.
- **Administrator Interface (`ROLE_ADMIN`):**
  - Category & Product Catalog CRUD.
  - Inventory stock adjustment dashboard.
  - Delivery Zone & Method configuration.
  - Order management (filter all orders, confirm `PENDING_PAYMENT` -> `CONFIRMED`, update status) and Shipment status updates.
