# Windows Setup Guide

Step-by-step guide for running the E-Commerce Microservices Platform on **Windows 10/11** using **PowerShell**.

---

## 1. Prerequisites & Verification

Open PowerShell and verify each tool:

```powershell
java -version
$env:JAVA_HOME
git --version
node --version
npm --version
docker --version
docker compose version
wsl --status
```

### Required Versions
- **Java JDK 25+** (compiled with `--release 25`; `JAVA_HOME` set to your JDK root)
- **Git**
- **Node.js 20+ & npm** (for local frontend dev/tests)
- **Docker Desktop for Windows** with **WSL 2** enabled (at least 4 GB RAM allocated to Docker; 8 GB+ system RAM recommended)

---

## 2. Clone & Environment Configuration

1. Open PowerShell in the project root (`c:\Users\rahul\Downloads\E-Commerce App`).
2. Create `.env` from `.env.example` (never commit `.env`):
   ```powershell
   if (-not (Test-Path .env)) { Copy-Item .env.example .env }
   ```
3. Review `.env` if you want to customize passwords or set static `JWT_RSA_PRIVATE_KEY` / `JWT_RSA_PUBLIC_KEY`.

---

## 3. Option A: Run the Complete Stack in Docker (Recommended for Beginners)

```powershell
# 1. Validate compose file
docker compose --profile full config -q

# 2. Build all 9 Spring Boot services + React/Nginx frontend
docker compose --profile full build

# 3. Start all 14 containers and wait for health checks
docker compose --profile full up -d --wait

# 4. Verify all 14 containers are Up (healthy)
docker compose --profile full ps
```

> **Note:** On a cold first boot, all backend JVMs start in parallel and `auth-service` may take ~120–150 seconds. If `--wait` times out on the first pass, wait 20 seconds and re-run `docker compose --profile full up -d --wait`.

### Open the Dashboards
- **Storefront & Admin UI:** http://localhost:3000
- **API Gateway Health:** http://localhost:8080/actuator/health
- **RabbitMQ Management UI:** http://localhost:15672
- **Mailpit Email Inbox:** http://localhost:8025

---

## 4. Option B: Run Infrastructure in Docker + Services Locally

1. Start PostgreSQL, Redis, RabbitMQ, and Mailpit:
   ```powershell
   .\scripts\infra-start.ps1
   .\scripts\infra-status.ps1
   ```
2. Build all 9 backend modules:
   ```powershell
   cd backend
   .\mvnw.cmd clean compile
   ```
3. Run an individual microservice (for example, `auth-service` or `api-gateway`):
   ```powershell
   .\mvnw.cmd -pl auth-service spring-boot:run
   ```
   *(Set required environment variables from `.env` before running locally, e.g. Redis port `6380` on host vs `6379` inside Docker.)*
4. Run the React frontend locally in dev mode:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```

---

## 5. Creating an Admin Account for Testing

By default, `POST /api/v1/auth/register` assigns the `CUSTOMER` role. To promote a registered user to `ADMIN` for local testing:

```powershell
docker exec ecommerce-postgres psql -U postgres -d auth_db -c "INSERT INTO user_roles (user_id, role_id) SELECT u.id, r.id FROM users u, roles r WHERE u.email = 'admin@example.com' AND r.name = 'ADMIN' ON CONFLICT DO NOTHING;"
```

Then log in again (`POST /api/v1/auth/login`) so the new JWT includes `ADMIN`.

---

## 6. Safe Shutdown

```powershell
# Stop all containers without deleting database volumes
docker compose --profile full stop

# Or stop infrastructure only
.\scripts\infra-stop.ps1
```

> **Never run `docker compose down -v`** — that deletes named volumes (`pgdata`, `redisdata`, `rabbitmqdata`, `mailpitdata`).
