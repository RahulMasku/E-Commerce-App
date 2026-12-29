# End-to-End Integration Test Report (Prompt 17)

**Date:** 2026-12-17  
**Environment:** Windows Docker Desktop (`docker compose --profile full`, 14 healthy containers) + Maven Backend Test Suite (`.\mvnw.cmd test`)

---

## 1. Automated Backend Test Suite (JUnit 5, Mockito, Testcontainers)

Command executed: `.\mvnw.cmd test` in `backend/` (Exit Code `0`, `12m47s`).

| Module | Tests Run | Failures | Errors | Skipped | Status |
|---|---:|---:|---:|---:|---|
| `api-gateway` | 7 | 0 | 0 | 0 | PASS |
| `auth-service` | 7 | 0 | 0 | 0 | PASS |
| `customer-service` | 6 | 0 | 0 | 0 | PASS |
| `product-catalog-service` | 6 | 0 | 0 | 0 | PASS |
| `inventory-service` | 8 | 0 | 0 | 0 | PASS |
| `cart-service` | 4 | 0 | 0 | 0 | PASS |
| `order-service` | 6 | 0 | 0 | 0 | PASS |
| `notification-service` | 4 | 0 | 0 | 0 | PASS |
| `delivery-service` | 4 | 0 | 0 | 0 | PASS |
| **Total** | **52** | **0** | **0** | **0** | **PASS** |

---

## 2. Live End-to-End Integration Tests (Tests 1–10)

All external requests were routed through API Gateway (`http://localhost:8080/api/v1`) against the live 14-container Docker Compose stack.

### Test 1: Authentication — PASS
- Registered customer and admin accounts (`POST /api/v1/auth/register`).
- Logged in and received RSA-signed JWT `accessToken` + `refreshToken` (`POST /api/v1/auth/login`).
- Rotated refresh token (`POST /api/v1/auth/refresh`) and verified old/logged-out token revocation (`POST /api/v1/auth/logout` -> subsequent refresh returns `401`).
- Verified `/api/v1/auth/me` and invalid password rejection (`401`).

### Test 2: Customer — PASS
- Created customer profile (`POST /api/v1/customers/me`), added multiple addresses (`POST /api/v1/customers/me/addresses`), updated address (`PUT`), set default address (`PATCH .../default`), and retrieved profile (`GET /api/v1/customers/me`).

### Test 3: Product Catalog — PASS
- Created category (`POST /api/v1/categories`) and products (`POST /api/v1/products`) as `ADMIN` (`slug` required).
- Updated product price (`PUT /api/v1/products/{id}`), searched by keyword (`?q=...`), filtered by category and price range, and retrieved product details (`GET /api/v1/products/{id}`).

### Test 4: Inventory — PASS
- Created inventory (`POST /api/v1/inventory`), added stock (`POST /api/v1/inventory/{id}/add`), and checked availability (`GET /api/v1/inventory/{id}`).
- Verified API Gateway blocks external `/api/v1/inventory/reservations/**` with `403 Forbidden`.
- Verified internal reservation and release via `X-Internal-Service-Token` (`RESERVED` -> available `10 -> 8`, `RELEASED` -> available `8 -> 10`).
- **Concurrent stock reservations:** 2 parallel threads raced for 1 remaining unit; exactly **1/2** succeeded (`RESERVED`), preventing overselling.

### Test 5: Cart — PASS
- Added products (`POST /api/v1/cart/items`), updated quantity (`PUT`), removed an item (`DELETE`), retrieved cart (`GET /api/v1/cart`), and verified authoritative server-side subtotal calculation (`360.00`).

### Test 6: Delivery — PASS
- Verified serviceable postal code `560001` (`IN`) -> `serviceable=true`.
- Generated delivery quote (`POST /api/v1/delivery/quote` for `STANDARD`) with `quoteId` and `deliveryFee`.
- Verified unavailable postal code `999999` -> `serviceable=false`.

### Test 7: Order — PASS
- Checked out with valid address and `Idempotency-Key` (`POST /api/v1/orders/checkout`).
- Created order `ORD-L2RPWZNQV0J` in `PENDING_PAYMENT` with immutable item snapshots, verified `totalAmount == subtotalAmount + deliveryFee`, verified inventory reserved (`10 -> 7` available, `3` reserved), and verified cart cleared (`0` items).

### Test 8: Notification — PASS
- Verified `order.created` event persisted in `order_db.outbox_events`, published to RabbitMQ `ecommerce.events`, consumed by `notification-service`, and delivered to Mailpit (`http://localhost:8025/api/v1/messages`).
- Re-published the identical `order.created` payload to `ecommerce.events` via `rabbitmqadmin` and confirmed **no duplicate email** was sent (`before=1, after=1`).

### Test 9: Failure Scenarios (13/13 Cases) — PASS
1. **Invalid JWT:** `401 Unauthorized`
2. **Unauthorized admin request (`CUSTOMER` -> `POST /categories`):** `403 Forbidden`
3. **Empty cart checkout:** Rejected (`400`/`422`)
4. **Inactive product:** Deactivated via `PATCH /products/{id}/deactivate`; `POST /cart/items` rejected
5. **Insufficient inventory:** Rejected; available stock remained `7`
6. **Invalid delivery address:** Rejected (`400`/`404`)
7. **Failed inventory reservation:** No partial or leaked stock reservation
8. **Duplicate checkout (`Idempotency-Key` replay):** Returned existing `ORD-L2RPWZNQV0J` without duplicating order or stock deduction
9. **Concurrent checkout (2 customers racing for 1 unit):** Exactly **1/2** succeeded (`PENDING_PAYMENT`)
10. **Order cancellation:** `POST /orders/{id}/cancel` transitioned to `CANCELLED` and released inventory (`available=10, reserved=0`)
11. **Unpaid order expiration:** Advanced `payment_expires_at` in `order_db`; `OrderExpiryScheduler` marked order `EXPIRED`
12. **Inventory release after expiration:** Verified stock restored (`available=10, reserved=0`)
13. **RabbitMQ temporarily unavailable:** Stopped `ecommerce-rabbitmq`; checkout still succeeded (`ORD-2V9XP4X1928G` in `PENDING_PAYMENT`); after restarting `ecommerce-rabbitmq`, `OutboxPublisher` drained the event and Mailpit received the email.

### Test 10: Docker Restart & Persistence — PASS
- Restarted `auth-service`, `order-service`, `cart-service`, `api-gateway`, and `frontend`; all returned to `Up (healthy)`.
- Verified `auth_db` and `order_db` persistence (re-login + `GET /orders/{id}` returned `ORD-L2RPWZNQV0J`), Redis cart connectivity, `GET /api/v1/delivery/fee-rules` (`200`, 2 rules), `/api/v1/cart/internal/**` external block (`403`), and Frontend HTTP `200`.

---

## 3. Artifacts & Remaining Limitations

- **Postman Collection:** [ecommerce-platform.postman_collection.json](file:///c:/Users/rahul/Downloads/E-Commerce%20App/postman/ecommerce-platform.postman_collection.json)
- **Postman Environment:** [ecommerce-platform.postman_environment.json](file:///c:/Users/rahul/Downloads/E-Commerce%20App/postman/ecommerce-platform.postman_environment.json)

### Known Limitations (No New Features Added)
1. **`customer.registered` publishing:** `notification-service` has a consumer and template for `customer.registered`, but `auth-service` / `customer-service` do not currently publish `customer.registered` events automatically on registration (whereas `order.created`, `order.cancelled`, and `order.expired` are published automatically via `order-service`'s transactional outbox).
2. **Ephemeral RSA signing keys:** When `JWT_RSA_PRIVATE_KEY` and `JWT_RSA_PUBLIC_KEY` are unset in `.env`, `auth-service` generates an ephemeral 2048-bit RSA keypair on startup; restarting `auth-service` therefore requires clients to re-login or refresh tokens.
3. **Internal reservation API:** `/api/v1/inventory/reservations/**` is intentionally denied at the API Gateway (`403`) and requires `X-Internal-Service-Token` on internal service-to-service calls.
