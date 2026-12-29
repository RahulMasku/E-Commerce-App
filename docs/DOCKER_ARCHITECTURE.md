# Docker & Container Architecture

## 1. Container Topology

```mermaid
flowchart LR
    subgraph DockerNet["Docker Bridge Network: ecommerce-net"]
        FE["frontend (Nginx :3000 -> :80)"]
        GW["api-gateway (:8080)"]
        Auth["auth-service (:8081)"]
        Cust["customer-service (:8082)"]
        Prod["product-catalog-service (:8083)"]
        Inv["inventory-service (:8084)"]
        Cart["cart-service (:8085)"]
        Order["order-service (:8086)"]
        Notif["notification-service (:8087)"]
        Deliv["delivery-service (:8088)"]

        PG[("postgres:17-alpine (:5432)<br/>7 isolated DBs")]
        Redis[("redis:7-alpine (:6379)")]
        RMQ[("rabbitmq:4-management-alpine (:5672, :15672)")]
    end

    FE --> GW
    GW --> Auth & Cust & Prod & Inv & Cart & Order & Notif & Deliv
    Auth & Cust & Prod & Inv & Order & Notif & Deliv --> PG
    Cart & Prod --> Redis
    Auth & Cust & Inv & Order & Notif & Deliv --> RMQ
```

---

## 2. Multi-Stage Backend Dockerfile Strategy

Every one of the 9 microservices has its own `Dockerfile` using a multi-stage build:
1. **Builder stage:** `maven:3.9-eclipse-temurin-25-alpine` (or `25-jdk-alpine`) builds the specific module (`mvn -pl <service> -am package -DskipTests`).
2. **Runtime stage:** `eclipse-temurin:25-jre-alpine` runs as a non-root `appuser` with `HEALTHCHECK` hitting `/actuator/health`.
3. **Frontend Dockerfile:** `node:22-alpine` builds the Vite bundle (`npm run build`), served by `nginx:alpine` with SPA fallback and `/api` reverse-proxy option.

---

## 3. Resource & Memory Tuning (Windows Host Optimization)

Because the development machine has **7.56 GB total RAM** and Docker Engine currently reports **~1.92 GiB** allocated memory:
- **Single PostgreSQL Container with Init Script:** One `postgres:17-alpine` container initializes all 7 databases (`auth_db`, `customer_db`, `product_db`, `inventory_db`, `order_db`, `delivery_db`, `notification_db`) and 7 least-privilege roles via `docker/postgres/init-databases.sql`.
- **JVM Memory Caps:** Every backend container sets `JAVA_TOOL_OPTIONS=-XX:+UseZGC -Xms64m -Xmx160m -XX:MaxMetaspaceSize=96m` (overridable via `.env`) and Docker `mem_limit` caps, allowing all services + infrastructure to fit comfortably if Docker Desktop memory limit is raised to 4 GB, or run in **Compose Profiles** (`infra`, `core`, `full`) when memory is constrained.
- **Healthchecks & `depends_on`:** Every service waits for `postgres` (`pg_isready`), `redis` (`redis-cli ping`), and `rabbitmq` (`rabbitmq-diagnostics ping`) to be `service_healthy`.

---

## 4. Safe Docker Operations

- **Persistent Volumes:** `pgdata`, `redisdata`, `rabbitmqdata` store state across restarts.
- **Safety Rule:** **Never run `docker compose down -v`** (which destroys database volumes). Use `docker compose stop` or `docker compose down` without `-v`.
