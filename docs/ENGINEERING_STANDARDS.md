# Engineering Standards & Observability

All 9 microservices implement these standards **independently** inside their own codebase (no shared domain-model library).

---

## 1. Standard API Response Format (`ApiResponse<T>`)

All successful JSON responses wrap payloads in a uniform envelope:

```json
{
  "success": true,
  "message": "Operation completed",
  "data": { },
  "timestamp": "2026-12-17T08:45:00Z",
  "correlationId": "7f3c2e10-..."
}
```

---

## 2. Standard Error Response Structure (`ApiErrorResponse`)

All errors return a consistent JSON structure:

```json
{
  "success": false,
  "timestamp": "2026-12-17T08:45:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/...",
  "correlationId": "7f3c2e10-...",
  "fieldErrors": {
    "email": "must be a well-formed email address"
  }
}
```

---

## 3. Global Exception Handling & DTO Validation

- Every service uses Jakarta Bean Validation (`spring-boot-starter-validation`) on request DTOs (`@Valid`, `@NotBlank`, `@NotNull`, `@Positive`, `@Email`, etc.).
- Every service defines a `@RestControllerAdvice` `GlobalExceptionHandler` handling:
  - `MethodArgumentNotValidException` -> `400 Bad Request` with `fieldErrors`
  - `ConstraintViolationException` -> `400 Bad Request`
  - `HttpMessageNotReadableException` -> `400 Bad Request`
  - `ResourceNotFoundException` -> `404 Not Found`
  - `BusinessException` -> configurable `HttpStatus` (e.g. `409 Conflict`, `422 Unprocessable Entity`)
  - `Exception` -> `500 Internal Server Error` (safe generic message; full stack trace logged with `correlationId`)

---

## 4. Package & Naming Conventions

Each microservice follows:
```text
com.ecommerce.<service>/
├── api/                 # Controllers, Request/Response DTOs
├── application/         # Use-case services, mappers
├── domain/              # Entities, enums, repository interfaces
├── infrastructure/      # JPA, Flyway, RestClient, RabbitMQ, Redis
└── common/
    ├── api/             # ApiResponse, ApiErrorResponse
    ├── config/          # OpenApiConfig
    ├── exception/       # GlobalExceptionHandler, BusinessException, ResourceNotFoundException
    └── web/             # CorrelationIdFilter
```

---

## 5. Structured Logging & Correlation ID Propagation

- `CorrelationIdFilter` (highest precedence `OncePerRequestFilter`) reads `X-Correlation-Id` from incoming requests or generates a UUID, stores it in SLF4J `MDC` (`correlationId`), sets the `X-Correlation-Id` response header, and clears `MDC` in `finally`.
- Logging pattern includes timestamp, level, service name, thread, `correlationId`, logger, and message:
  `%d{yyyy-MM-dd'T'HH:mm:ss.SSSXXX} %-5level [${spring.application.name}] [%thread] [cid=%X{correlationId:-none}] %logger{36} - %msg%n`
- Log levels are environment-configurable via `LOG_LEVEL_ROOT` (default `INFO`) and `LOG_LEVEL_APP` (default `INFO`).

---

## 6. Actuator Health, Liveness & Readiness

Every service exposes:
- `GET /actuator/health`
- `GET /actuator/health/liveness` (`management.endpoint.health.probes.enabled=true`)
- `GET /actuator/health/readiness`
- `GET /actuator/info`

---

## 7. Database Migration Conventions (Flyway)

- Migrations live in `src/main/resources/db/migration/` inside each service.
- Naming: `V{version}__{snake_case_description}.sql` (e.g. `V1__init_auth_schema.sql`).
- Migrations are immutable once applied; schema changes require a new versioned script.

---

## 8. OpenAPI Documentation Conventions

- All services include `springdoc-openapi-starter-webmvc-ui` (`3.2.0`).
- Swagger UI: `/swagger-ui.html` | OpenAPI JSON: `/v3/api-docs`.
- Every service configures an `OpenAPI` bean with service metadata and a `bearerAuth` (`JWT`) security scheme.
