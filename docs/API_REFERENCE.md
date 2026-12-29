# API Reference

All external requests go through **API Gateway** at `http://localhost:8080`.  
Standard response envelope (`ApiResponse<T>`):
```json
{
  "success": true,
  "message": "OK",
  "data": {},
  "timestamp": "2026-12-17T18:00:00Z",
  "correlationId": "uuid"
}
```

---

## 1. Auth Service (`/api/v1/auth/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/api/v1/auth/register` | Public | Register a new `CUSTOMER` account; returns `accessToken` + `refreshToken` |
| `POST` | `/api/v1/auth/login` | Public | Authenticate with email/password; returns JWT + refresh token |
| `POST` | `/api/v1/auth/refresh` | Public | Rotate refresh token and issue a new access token |
| `POST` | `/api/v1/auth/logout` | Bearer | Revoke refresh token |
| `GET` | `/api/v1/auth/me` | Bearer | Get authenticated user profile & roles |
| `GET` | `/.well-known/jwks.json` | Public | RSA public key set for JWT verification |

---

## 2. Customer Service (`/api/v1/customers/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/api/v1/customers/me` | `CUSTOMER` | Create own customer profile |
| `GET` | `/api/v1/customers/me` | `CUSTOMER` | Retrieve own profile |
| `PUT` | `/api/v1/customers/me` | `CUSTOMER` | Update own profile |
| `GET` | `/api/v1/customers/me/addresses` | `CUSTOMER` | List own delivery addresses |
| `POST` | `/api/v1/customers/me/addresses` | `CUSTOMER` | Add delivery address |
| `PUT` | `/api/v1/customers/me/addresses/{id}` | `CUSTOMER` | Update delivery address |
| `PATCH` | `/api/v1/customers/me/addresses/{id}/default` | `CUSTOMER` | Set default delivery address |
| `DELETE` | `/api/v1/customers/me/addresses/{id}` | `CUSTOMER` | Delete delivery address |
| `GET` | `/api/v1/customers` | `ADMIN` | List customers (paginated) |
| `PATCH` | `/api/v1/customers/{id}/status` | `ADMIN` | Update customer account status |

---

## 3. Product Catalog Service (`/api/v1/categories/**`, `/api/v1/products/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/api/v1/categories` | Public | List categories |
| `POST` | `/api/v1/categories` | `ADMIN` | Create category (`name`, `slug`, `description`) |
| `PUT` | `/api/v1/categories/{id}` | `ADMIN` | Update category |
| `DELETE` | `/api/v1/categories/{id}` | `ADMIN` | Delete category |
| `GET` | `/api/v1/products` | Public | Search/filter/sort/paginate products (`q`, `categoryId`, `brand`, `minPrice`, `maxPrice`, `page`, `size`, `sort`) |
| `GET` | `/api/v1/products/{id}` | Public | Get active product details |
| `POST` | `/api/v1/products` | `ADMIN` | Create product (`sku`, `name`, `slug`, `categoryId`, `price`, etc.) |
| `PUT` | `/api/v1/products/{id}` | `ADMIN` | Update product |
| `PATCH` | `/api/v1/products/{id}/activate` | `ADMIN` | Activate product |
| `PATCH` | `/api/v1/products/{id}/deactivate` | `ADMIN` | Deactivate product |
| `DELETE` | `/api/v1/products/{id}` | `ADMIN` | Soft-delete product |
| `POST` | `/api/v1/products/batch` | Internal only | Blocked (`403`) at API Gateway |

---

## 4. Inventory Service (`/api/v1/inventory/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/api/v1/inventory/{productId}` | Public | Get product stock (`totalQuantity`, `reservedQuantity`, `availableQuantity`) |
| `GET` | `/api/v1/inventory/availability` | Public | Batch availability check |
| `POST` | `/api/v1/inventory` | `ADMIN` | Create inventory record |
| `POST` | `/api/v1/inventory/{productId}/add` | `ADMIN` | Add stock |
| `POST` | `/api/v1/inventory/{productId}/reduce` | `ADMIN` | Controlled stock reduction |
| `PUT` | `/api/v1/inventory/{productId}` | `ADMIN` | Update stock level |
| `POST` | `/api/v1/inventory/reservations` | Internal only | Blocked (`403`) at gateway; requires `X-Internal-Service-Token` |
| `POST` | `/api/v1/inventory/reservations/{id}/release` | Internal only | Blocked (`403`) at gateway; requires `X-Internal-Service-Token` |

---

## 5. Cart Service (`/api/v1/cart/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/api/v1/cart` | `CUSTOMER` | Retrieve cart with live prices & recalculated subtotal |
| `POST` | `/api/v1/cart/items` | `CUSTOMER` | Add item (`productId`, `quantity`) |
| `PUT` | `/api/v1/cart/items/{productId}` | `CUSTOMER` | Update item quantity |
| `DELETE` | `/api/v1/cart/items/{productId}` | `CUSTOMER` | Remove item from cart |
| `DELETE` | `/api/v1/cart` | `CUSTOMER` | Clear entire cart |
| `GET` | `/api/v1/cart/internal/{customerId}` | Internal only | Blocked (`403`) at API Gateway |

---

## 6. Delivery Service (`/api/v1/delivery/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/api/v1/delivery/serviceability` | Bearer | Check postal code serviceability (`postalCode`, `country`) |
| `POST` | `/api/v1/delivery/quote` | Bearer | Calculate delivery fee & quote (`quoteId`, `deliveryFee`, `expiresAt`) |
| `GET/POST/PUT` | `/api/v1/delivery/zones/**` | `ADMIN` | Manage delivery zones |
| `GET/POST/DELETE` | `/api/v1/delivery/postal-codes/**` | `ADMIN` | Manage serviceable postal codes |
| `GET/POST/PUT` | `/api/v1/delivery/methods/**` | `ADMIN` | Manage delivery methods |
| `GET/POST/PUT` | `/api/v1/delivery/fee-rules/**` | `ADMIN` | Manage configurable fee rules & free-delivery thresholds |

---

## 7. Order Service (`/api/v1/orders/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/api/v1/orders/checkout` | `CUSTOMER` | Idempotent checkout (`Idempotency-Key` header required); reaches `PENDING_PAYMENT` |
| `GET` | `/api/v1/orders` | `CUSTOMER` / `ADMIN` | Paginated order history |
| `GET` | `/api/v1/orders/{orderId}` | `CUSTOMER` / `ADMIN` | Order details + immutable item snapshots + status history |
| `GET` | `/api/v1/orders/number/{orderNumber}` | `CUSTOMER` / `ADMIN` | Lookup order by `orderNumber` |
| `POST` | `/api/v1/orders/{orderId}/cancel` | `CUSTOMER` / `ADMIN` | Idempotently cancel `PENDING_PAYMENT` order & release stock |

---

## 8. Notification Service (`/api/v1/notifications/**`)
| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/api/v1/notifications/me` | `CUSTOMER` | List customer's notifications (paginated) |
| `PATCH` | `/api/v1/notifications/{id}/read` | `CUSTOMER` | Mark notification as read |
| `GET` | `/api/v1/notifications` | `ADMIN` | List all notifications |
| `POST` | `/api/v1/notifications/{id}/retry` | `ADMIN` | Retry failed notification |
