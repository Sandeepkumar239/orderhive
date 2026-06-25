# 08 — HTTP API reference

The **only public API** in OrderHive lives on `order-service` (port `8081`). All other services are internal and only react to Kafka events. They expose actuator endpoints (health, metrics) but no business APIs.

This page is a copy-paste-ready reference. For an interactive version, browse <http://localhost:8081/swagger-ui.html> once the service is running.

---

## Base URL

```
http://localhost:8081
```

---

## Common: error response envelope

When something goes wrong, the response is **always** this shape:

```json
{
  "code": "bad_request",
  "message": "human-friendly explanation",
  "timestamp": "2026-06-25T12:34:56.789Z"
}
```

| `code` | HTTP status | When |
|---|---|---|
| `bad_request` | 400 | Request body fails validation |
| `not_found` | 404 | Order id doesn't exist |
| `conflict` | 409 | Idempotency-Key reused with a different body, or invalid state transition |
| `internal_error` | 500 | Anything unexpected (logged server-side) |

---

## `POST /api/orders` — Place a new order

Creates an order, returns immediately with `PENDING_PAYMENT`, and asynchronously kicks off the event choreography that ends at `PAID` (or `CANCELLED` if payment is declined).

### Request

**Headers**

| Header | Required? | Notes |
|---|---|---|
| `Content-Type` | yes | Must be `application/json` |
| `Idempotency-Key` | optional but recommended | Any string. Re-sending the same key with the same body returns the cached response; with a different body returns 409. |

**Body**

```json
{
  "customerId": "cust-001",
  "currency": "USD",
  "items": [
    { "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 },
    { "sku": "MUG-7",   "quantity": 1, "unitPriceCents": 799  }
  ]
}
```

| Field | Type | Required | Constraints |
|---|---|---|---|
| `customerId` | string | yes | non-blank, ≤ 64 chars |
| `currency` | string | no | exactly 3 chars (ISO 4217); defaults to `USD` if omitted |
| `items` | array | yes | non-empty |
| `items[].sku` | string | yes | non-blank, ≤ 64 chars |
| `items[].quantity` | int | yes | ≥ 1 |
| `items[].unitPriceCents` | long | yes | ≥ 0 |

### Response — `201 Created`

```json
{
  "orderId": "b31bcc6a-8e7d-4f4e-9d44-2c2bb8a6b1de",
  "customerId": "cust-001",
  "status": "PENDING_PAYMENT",
  "currency": "USD",
  "totalCents": 3997,
  "items": [
    { "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 },
    { "sku": "MUG-7",   "quantity": 1, "unitPriceCents": 799  }
  ],
  "createdAt": "2026-06-25T12:34:56.789Z",
  "updatedAt": "2026-06-25T12:34:56.789Z"
}
```

Header: `Location: /api/orders/<orderId>`

### Error cases

| Status | Why |
|---|---|
| 400 | Body validation failed (missing field, wrong type, currency wrong length, negative quantity, …) |
| 409 | `Idempotency-Key` was reused with a different body |

### curl example

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 11111111-1111-1111-1111-111111111111' \
  -d '{
    "customerId": "cust-001",
    "items": [{ "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 }]
  }'
```

---

## `GET /api/orders/{id}` — Fetch one order

Returns the current state of an order, including the latest `status`.

### Request

| Path parameter | Type | Notes |
|---|---|---|
| `id` | UUID | The `orderId` returned by `POST /api/orders` |

### Response — `200 OK`

Same shape as the `POST` response, with the **current** status (e.g. `PAID` once the event choreography has finished).

```json
{
  "orderId": "b31bcc6a-8e7d-4f4e-9d44-2c2bb8a6b1de",
  "customerId": "cust-001",
  "status": "PAID",
  "currency": "USD",
  "totalCents": 3198,
  "items": [
    { "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 }
  ],
  "createdAt": "2026-06-25T12:34:56.789Z",
  "updatedAt": "2026-06-25T12:34:58.123Z"
}
```

### Error cases

| Status | Why |
|---|---|
| 400 | `id` is not a valid UUID |
| 404 | No order with that id |

### curl example

```bash
curl http://localhost:8081/api/orders/b31bcc6a-8e7d-4f4e-9d44-2c2bb8a6b1de
```

---

## Order status — what every value means

| `status` | Meaning |
|---|---|
| `PENDING_PAYMENT` | Initial state. Order was accepted; we're waiting for `PaymentAuthorized` or `PaymentFailed`. |
| `PAID` | Payment succeeded. (Today this is the terminal happy-path state. From Week 2 it will progress to `AWAITING_SHIPMENT`.) |
| `AWAITING_SHIPMENT` | Stock has been reserved, label not yet created. *(Set by Week 2 flow.)* |
| `SHIPPED` | A shipment has been dispatched. *(Set by Week 2 flow.)* |
| `CANCELLED` | Payment was declined (today). *(Week 2 will also set this when stock can't be reserved or the customer cancels.)* |

---

## Actuator endpoints (every service)

These are available on **every service** on its own port (8081–8085).

| Endpoint | Purpose |
|---|---|
| `GET /actuator/health` | `{"status":"UP"}` + component breakdown |
| `GET /actuator/info` | Build info, version |
| `GET /actuator/metrics` | List of metric names |
| `GET /actuator/metrics/{name}` | Drill into one metric |
| `GET /actuator/prometheus` | All metrics in Prometheus scrape format |
| `GET /v3/api-docs` | OpenAPI JSON (order-service only by default) |
| `GET /swagger-ui.html` | Interactive API UI (order-service only by default) |

---

## Where to go next

- Run every endpoint in one click → [`11-POSTMAN-GUIDE.md`](11-POSTMAN-GUIDE.md)
- Run scenario-based manual tests → [`10-TEST-CASES.md`](10-TEST-CASES.md)
- API not responding? → [`12-TROUBLESHOOTING.md`](12-TROUBLESHOOTING.md)
