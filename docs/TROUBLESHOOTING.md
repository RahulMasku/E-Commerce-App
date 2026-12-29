# Troubleshooting Guide (Windows & Docker)

---

## 1. Docker `up -d --wait` Times Out on Cold Start
**Symptom:** `container ecommerce-auth-service is unhealthy` during the first `docker compose --profile full up -d --wait`.  
**Cause:** On an 8 GB Windows host, booting 7+ Spring Boot JVMs simultaneously can take ~120–150s for `auth-service` to finish Flyway + Hibernate + Tomcat startup.  
**Fix:** Wait 15–30 seconds, check `docker compose --profile full ps`, and re-run:
```powershell
docker compose --profile full up -d --wait
```

---

## 2. Port `6379` Already in Use on Windows
**Symptom:** Docker fails to bind `127.0.0.1:6379` for `ecommerce-redis`.  
**Cause:** Another local Redis/Memurai service is already listening on `6379`.  
**Resolution:** `docker-compose.yml` already maps host `127.0.0.1:6380` -> container `6379`. Internal Docker containers still connect to `redis:6379`, while host tools connect to `127.0.0.1:6380`.

---

## 3. `mvnw` Fails Inside Alpine Docker Build (`\r` / CRLF Error)
**Symptom:** `env: can't execute 'sh\r': No such file or directory`.  
**Cause:** Windows Git checkout converted `backend/mvnw` to CRLF (`\r\n`).  
**Fix:** Ensure `backend/mvnw` uses LF (`\n`) line endings (already configured in `.gitattributes` / repo).

---

## 4. `401 Unauthorized` After Restarting `auth-service`
**Symptom:** Previously issued JWTs return `401` after `ecommerce-auth-service` restarts.  
**Cause:** When `JWT_RSA_PRIVATE_KEY` and `JWT_RSA_PUBLIC_KEY` are unset in `.env`, `auth-service` generates an ephemeral 2048-bit RSA keypair on startup, and `api-gateway` caches the old JWKS for up to `300s` (or refreshes on new `kid`).  
**Fix:** Log in again or call `POST /api/v1/auth/refresh`, or configure static RSA keys in `.env`.

---

## 5. `403 Forbidden` on `/api/v1/inventory/reservations/**` or `/api/v1/cart/internal/**`
**Cause:** Intentional security boundary! `api-gateway` denies external access to internal service-to-service endpoints. Only internal services (like `order-service`) call them using `X-Internal-Service-Token`.

---

## 6. No Registration Email in Mailpit
**Check:** `notification-service` consumes `order.created`, `order.cancelled`, and `order.expired` automatically from `order-service`'s transactional outbox. `auth-service` / `customer-service` do not currently publish `customer.registered` automatically. Order emails appear at http://localhost:8025.

---

## 7. Maven Testcontainers Fails Locally
**Symptom:** `.\mvnw.cmd test` fails to start PostgreSQL/Redis/RabbitMQ containers.  
**Fix:** Ensure **Docker Desktop** is running before executing `.\mvnw.cmd test` in `backend/`.

---

## 8. Useful Diagnostic Commands (PowerShell)
```powershell
# Check all container statuses
docker compose --profile full ps

# Inspect logs for a specific service
docker logs --tail 100 ecommerce-api-gateway
docker logs --tail 100 ecommerce-order-service

# Check container memory/CPU usage
docker stats --no-stream

# Inspect PostgreSQL databases
docker exec ecommerce-postgres psql -U postgres -l
```
