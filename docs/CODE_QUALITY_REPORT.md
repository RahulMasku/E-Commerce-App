# Code Quality Audit Report (Prompt 18)

**Scope:** All 9 backend microservices (`backend/`) and `frontend/`.

---

## 1. Critical Issues — Fixed vs. Future Improvements

### Fixed in This Audit
1. **`delivery-service` Lazy Proxy Serialization Risk on Admin Endpoints (`CRITICAL`):**
   - `DeliveryFeeRuleRepository` (`findAll`, `findAllByZoneIdAndActiveTrue`) and `ServiceablePostalCodeRepository` (`findAllByZoneId`) had `FetchType.LAZY` `@ManyToOne` associations (`zone`, `method`) returned through `DeliveryController` with `spring.jpa.open-in-view: false`.
   - **Fix:** Added `@EntityGraph(attributePaths = {"zone", "method"})` and `@EntityGraph(attributePaths = "zone")` on those repository queries, preventing `LazyInitializationException` and eliminating N+1 queries.
2. **`CartService` Marking Other Cart Items Unavailable on `addItem` / `updateItemQuantity` (`CRITICAL`):**
   - `backend/cart-service/.../CartService.java` passed `Map.of(product.id(), product)` to `buildResponse(cart, liveProducts)`, causing other items in multi-item carts to be flagged `available = false` (`lineTotal = 0`).
   - **Fix:** Updated `addItem`, `updateItemQuantity`, and `removeItem` to call `getCart(customerId)` when >1 item is in the cart (and `buildResponse` directly when 0–1 items).
3. **Fragile Outbox JSON Formatting & Missing `items` in `order.created` (`CRITICAL`):**
   - `backend/order-service/.../OrderPersistenceService.java` used `"""...""".formatted(...)` (vulnerable to unescaped quotes/newlines in cancellation `reason`) and omitted `items` from `order.created`, leaving `ORDER_CREATED` email item tables empty.
   - **Fix:** Injected `tools.jackson.databind.ObjectMapper` and serialized structured maps including `items`, `subtotalAmount`, and `deliveryFee`.

### Future Improvements (Prioritized)
1. **`NotificationService` Retry Transaction & Duplicate `FAILED` Rows (`HIGH`):** `NotificationService.handleDomainEvent` lacks `@Transactional` and performs a non-atomic `existsById(eventId)` check; if SMTP fails across 3 retries, up to 3 `FAILED` `notifications` rows can be created before DLQ routing. Key `Notification` by `eventId` (unique) and append `NotificationDeliveryAttempt` rows to the existing notification record.
2. **Eliminate Remaining N+1 Queries (`MEDIUM`):**
   - `ProductCatalogService`: add `@EntityGraph(attributePaths = "category")` and batch-fetch `ProductImage` via `findAllByProductIdIn(...)`.
   - `OrderService`: switch `Order.items` from `FetchType.EAGER` to `FetchType.LAZY` with `@EntityGraph` on single-order fetches and batch-load `OrderStatusHistory` for paginated lists.
3. **Database Indexing & Bounded Pagination (`MEDIUM`):**
   - Add FK/query indexes for `categories(parent_id)`, `stock_reservation_items(product_id)`, `stock_reservations(status, expires_at)`, `outbox_events(status, created_at)` in `inventory_db`, `orders(status, created_at)` in `order_db`, `serviceable_postal_codes(zone_id)`, `delivery_fee_rules(method_id)`, and `delivery_quotes(expires_at)` in `delivery_db`.
   - Paginate `InventoryService.getAuditHistory` and `OrderExpiryScheduler` batches; set `spring.data.web.pageable.max-page-size: 100`.
4. **Inventory Reservation Lock & Dead Outbox (`MEDIUM`):** Add `@Version` or `PESSIMISTIC_WRITE` on `StockReservation` during `releaseReservation`/`confirmReservation`, and either wire an `OutboxPublisher` in `inventory-service` or remove unused `outbox_events` writes.
5. **Outbox Multi-Replica Safety & Timeout Hygiene (`MEDIUM`):** Use `FOR UPDATE SKIP LOCKED` in `order-service`'s `OutboxPublisher`, move `rabbitTemplate.convertAndSend` outside `@Transactional`, add `RestClient` connect/read timeouts in `ServiceClients`, and remove unused `spring-boot-starter-validation` from `api-gateway/pom.xml`.
6. **Compilation Warning Cleanup (`LOW`):** Replace `@SuppressWarnings("unchecked")` on `claims.get("roles", List.class)` in `JwtValidationFilter` and `JwtAuthenticationFilter` with `List<?>` + `String::valueOf`.

---

## 2. Architecture & Quality Checks Summary
- **Microservices Independence:** No shared domain library; each service owns its schema and DTOs.
- **SOLID & Clean Architecture:** Saga orchestration (`OrderService`) is cleanly separated from short ACID transactions (`OrderPersistenceService`).
- **Concurrency:** `InventoryService` sorts `productId`s and uses `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) + `@Version`; `Order` uses `@Version` optimistic locking + `UNIQUE` `idempotency_key`.
- **RabbitMQ & DLQ:** `notification-service` configures durable `notification.events.q` with `ecommerce.dlx` / `notification.dlq` and exponential backoff retries.
