# Performance Audit Report (Prompt 18)

**Scope:** Database queries, HikariCP connection pools, Redis operations, API/network patterns, and live Docker container resource usage.

---

## 1. Live Container Resource Snapshot (`docker stats --no-stream`)

Measured on Windows Docker Desktop (`7.379 GiB` Docker memory limit) with all 14 containers running and healthy:

| Container | CPU % | Memory Usage | Mem % |
|---|---:|---:|---:|
| `ecommerce-order-service` | 0.93% | 289.4 MiB | 3.83% |
| `ecommerce-notification-service` | 0.08% | 284.8 MiB | 3.77% |
| `ecommerce-inventory-service` | 0.05% | 271.0 MiB | 3.59% |
| `ecommerce-auth-service` | 0.07% | 268.5 MiB | 3.55% |
| `ecommerce-customer-service` | 9.77% | 263.9 MiB | 3.49% |
| `ecommerce-product-catalog-service` | 0.08% | 262.5 MiB | 3.47% |
| `ecommerce-delivery-service` | 0.05% | 259.2 MiB | 3.43% |
| `ecommerce-api-gateway` | 0.28% | 226.1 MiB | 2.99% |
| `ecommerce-cart-service` | 4.12% | 225.5 MiB | 2.98% |
| `ecommerce-postgres` | 0.09% | 172.2 MiB | 2.28% |
| `ecommerce-rabbitmq` | 0.25% | 106.9 MiB | 1.41% |
| `ecommerce-mailpit` | 0.28% | 43.05 MiB | 0.57% |
| `ecommerce-redis` | 0.65% | 21.80 MiB | 0.29% |
| `ecommerce-frontend` | 0.00% | 8.26 MiB | 0.11% |
| **Total (14 containers)** | — | **~2.70 GiB** | **~36.6%** |

---

## 2. Findings & Optimizations

### Applied in This Audit
- **Delivery N+1 Elimination:** `@EntityGraph` on `DeliveryFeeRuleRepository` and `ServiceablePostalCodeRepository` removes per-row lazy queries for `zone` and `method`.
- **JWKS Refresh Throttling:** 10-second cooldown in `JwksKeyLocator` prevents synchronous HTTP spikes to `auth-service` when requests carry unknown `kid` headers.

### Future Performance Improvements
1. **Unnecessary DB Queries:**
   - `ProductCatalogService` triggers 1 + 2N queries per page (`category` lazy load + per-product `imageRepository` query). Batch-fetch images via `findAllByProductIdIn` and add `@EntityGraph(attributePaths = "category")`.
   - `OrderService.listOrders` triggers per-order `OrderStatusHistory` queries; batch-load histories by order IDs.
2. **HikariCP Connection Pool Settings:**
   - All 7 JPA services currently use HikariCP's default `maximum-pool-size: 10` (70 potential connections to a single PostgreSQL instance). Explicitly tune `spring.datasource.hikari.maximum-pool-size` (e.g., `5–8` for low-traffic services, `10–15` for `order-service`/`inventory-service`) and `minimum-idle: 2` to prevent connection exhaustion when scaling replicas.
3. **Redis Operations:**
   - No blocking `KEYS` commands are used anywhere (`cart-service` uses direct key lookups `cart:{customerId}`; `api-gateway` uses `INCR` + `EXPIRE`).
   - `CartService.getCart` rewrites the cart hash back to Redis on every `GET` even when unchanged; skip `saveCart` unless prices/availability actually changed.
4. **RestClient Timeouts & JVM Sizing:**
   - Configure explicit `connectTimeout` (e.g., `2s`) and `readTimeout` (e.g., `5s`) on `RestClient` instances in `order-service` (`ServiceClients`) and `cart-service` (`CatalogClient`) to prevent thread-pool starvation under downstream slowdowns.
   - `JAVA_TOOL_OPTIONS` (`-XX:+UseSerialGC -Xms32m -Xmx128m -XX:MaxMetaspaceSize=80m`) is intentionally tuned for local 8 GB Windows hosts; for production/high-concurrency loads, increase heap (`-Xmx256m`–`512m`) with `-XX:+UseG1GC` and add `deploy.resources.limits` in `docker-compose.yml`.
