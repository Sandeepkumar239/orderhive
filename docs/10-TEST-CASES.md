# 10 — Test cases (every scenario, with exact requests + expected responses)

This document lists the **important manual scenarios** you should be able to run and what the result should be.

Before each scenario, make sure the stack is up:

```bash
docker compose --profile core --profile app up -d --build
docker compose ps     # all 9 containers, all healthy
```

> Throughout this doc, `<orderId>` means "paste the UUID you got back from the previous request here".

---

## Test 1 — Happy path: place an order, watch it become PAID

**Step 1.A — POST a new order**

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 11111111-1111-1111-1111-111111111111' \
  -d '{
    "customerId": "cust-001",
    "items": [{ "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 }]
  }'
```

✅ **Pass criteria:**
- HTTP `201 Created`
- Response body has `"status": "PENDING_PAYMENT"`
- Response body has a UUID `orderId`
- Response body has non-null `createdAt` and `updatedAt`
- `totalCents` equals `2 × 1599` = `3198`

**Step 1.B — Wait ~2 seconds, then GET the order**

```bash
curl http://localhost:8081/api/orders/<orderId>
```

✅ **Pass criteria:**
- HTTP `200 OK`
- `"status": "PAID"`
- `updatedAt` is *later* than `createdAt`

---

## Test 2 — Idempotency: replay the same request

This is the safety net against double-clicks and retried HTTP calls.

**Step 2.A — Send the **exact same** request from Test 1 again** (same body, same `Idempotency-Key`):

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 11111111-1111-1111-1111-111111111111' \
  -d '{
    "customerId": "cust-001",
    "items": [{ "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 }]
  }'
```

✅ **Pass criteria:**
- Response body has the **same** `orderId` as Test 1
- No second row was created in the database. Verify with:
  ```bash
  docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
    -c "SELECT count(*) FROM orders WHERE customer_id='cust-001'"
  ```
  The count should be 1 (assuming you started from a clean stack).

---

## Test 3 — Fresh order, different key

**Step 3.A — Different `Idempotency-Key`, different items**

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 22222222-2222-2222-2222-222222222222' \
  -d '{
    "customerId": "cust-002",
    "items": [{ "sku": "MUG-7", "quantity": 3, "unitPriceCents": 799 }]
  }'
```

✅ **Pass criteria:** new `orderId`, `totalCents = 2397` (3 × 799), eventually becomes `PAID`.

---

## Test 4 — Validation: bad request body

**Step 4.A — Empty `customerId` and empty `items`**

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"","items":[]}'
```

✅ **Pass criteria:**
- HTTP `400 Bad Request`
- Response JSON has `"code": "bad_request"` and a `message` field listing **both** field errors (`customerId must not be blank`, `items must not be empty`)
- A `timestamp` field is present

**Step 4.B — Negative quantity**

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -d '{
    "customerId": "cust-001",
    "items": [{ "sku": "BOOK-42", "quantity": -1, "unitPriceCents": 1599 }]
  }'
```

✅ **Pass criteria:** HTTP `400`, error mentions `quantity` must be at least 1.

**Step 4.C — Currency wrong length**

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -d '{
    "customerId": "cust-001",
    "currency": "DOLLARS",
    "items": [{ "sku": "BOOK-42", "quantity": 1, "unitPriceCents": 1599 }]
  }'
```

✅ **Pass criteria:** HTTP `400`, error mentions `currency` size must be 3.

---

## Test 5 — 404: unknown order

```bash
curl -i http://localhost:8081/api/orders/00000000-0000-0000-0000-000000000000
```

✅ **Pass criteria:**
- HTTP `404 Not Found`
- Response JSON: `"code": "not_found"`, `"message": "Order not found: 00000000-..."`, plus `timestamp`.

---

## Test 6 — Payment decline path (publishes `PaymentFailed`)

By default the payment-service has `decline-probability = 0.0` (always approves). To test the decline path, restart the payment-service with declines forced ON.

**macOS / Linux:**

```bash
docker compose --profile app stop payment-service
docker compose --profile app rm -f payment-service
PAYMENT_DECLINE_PROBABILITY=1.0 docker compose --profile core --profile app up -d --no-deps payment-service
```

**Windows PowerShell:**

```powershell
docker compose --profile app stop payment-service
docker compose --profile app rm -f payment-service
$env:PAYMENT_DECLINE_PROBABILITY = "1.0"
docker compose --profile core --profile app up -d --no-deps payment-service
```

Now place an order with a brand-new `Idempotency-Key`:

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 33333333-3333-3333-3333-333333333333' \
  -d '{
    "customerId": "cust-003",
    "items": [{ "sku": "BOOK-42", "quantity": 1, "unitPriceCents": 1599 }]
  }'
```

Wait 2 seconds, then GET the order.

✅ **Pass criteria:** `"status": "CANCELLED"` (because `order-service` consumed `PaymentFailed`).

To restore approve-everything behaviour:

**macOS / Linux:**

```bash
docker compose --profile app stop payment-service
docker compose --profile app rm -f payment-service
PAYMENT_DECLINE_PROBABILITY=0.0 docker compose --profile core --profile app up -d --no-deps payment-service
```

**Windows PowerShell:**

```powershell
docker compose --profile app stop payment-service
docker compose --profile app rm -f payment-service
Remove-Item Env:PAYMENT_DECLINE_PROBABILITY -ErrorAction SilentlyContinue
docker compose --profile core --profile app up -d --no-deps payment-service
```

---

## Test 7 — Actuator / health

For **each** service port (8081–8085):

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8082/actuator/health
curl http://localhost:8083/actuator/health
curl http://localhost:8084/actuator/health
curl http://localhost:8085/actuator/health
```

✅ **Pass criteria:** every response is `{"status":"UP", ...}`.

---

## Test 8 — Custom Prometheus metrics from order-service

```bash
curl http://localhost:8081/actuator/prometheus | grep orderhive_outbox
```

✅ **Pass criteria:** at least two metrics:

```
orderhive_outbox_published_total{application="order-service"} <n>
orderhive_outbox_failed_total{application="order-service"} 0.0
```

Where `<n>` equals the number of orders you've placed so far.

---

## Test 9 — Topics are correctly provisioned

```bash
docker exec orderhive-kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 --list
```

✅ **Pass criteria:** all 6 business topics are listed:

```
orders.OrderCreated
payments.PaymentAuthorized
payments.PaymentFailed
inventory.StockReserved
inventory.OutOfStock
shipping.ShipmentDispatched
```

And each one has 3 partitions:

```bash
docker exec orderhive-kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 \
  --describe --topic orders.OrderCreated
```

✅ **Pass criteria:** `PartitionCount: 3`.

---

## Test 10 — All 5 consumer groups are active

```bash
docker exec orderhive-kafka /opt/kafka/bin/kafka-consumer-groups.sh \
  --bootstrap-server localhost:9092 --list
```

✅ **Pass criteria:** the list contains all five:

```
order-service
payment-service
inventory-service
shipping-service
notification-service
```

---

## Test 11 — Outbox events are marked published

After Test 1 ran successfully:

```bash
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT event_type, topic, published_at IS NOT NULL AS published FROM outbox_event"
```

✅ **Pass criteria:** every row has `published = t` (true).

---

## Test 12 — Consumer ledger (idempotent consumption)

After Test 1:

```bash
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT consumer_group, count(*) FROM processed_event GROUP BY consumer_group"

docker exec orderhive-postgres psql -U orderhive -d orderhive_payments \
  -c "SELECT consumer_group, count(*) FROM processed_event GROUP BY consumer_group"
```

✅ **Pass criteria:**
- `order-service` consumer group has at least 1 entry (it consumed `PaymentAuthorized`).
- `payment-service` consumer group has at least 1 entry (it consumed `OrderCreated`).

---

## Test 13 — Concurrency / throughput sanity

Hammer 20 orders in parallel with random idempotency keys:

**macOS / Linux:**

```bash
for i in $(seq 1 20); do
  curl -s -X POST http://localhost:8081/api/orders \
    -H 'Content-Type: application/json' \
    -H "Idempotency-Key: $(uuidgen)" \
    -d '{
      "customerId": "cust-load",
      "items":[{"sku":"BOOK-42","quantity":1,"unitPriceCents":1599}]
    }' &
done
wait
```

**Windows PowerShell:**

```powershell
1..20 | ForEach-Object -Parallel {
  $key = [guid]::NewGuid().ToString()
  Invoke-RestMethod -Method POST -Uri http://localhost:8081/api/orders `
    -ContentType 'application/json' `
    -Headers @{'Idempotency-Key'=$key} `
    -Body '{"customerId":"cust-load","items":[{"sku":"BOOK-42","quantity":1,"unitPriceCents":1599}]}'
} -ThrottleLimit 10
```

Wait 5 seconds, then:

```bash
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT status, count(*) FROM orders WHERE customer_id='cust-load' GROUP BY status"
```

✅ **Pass criteria:** **20 rows** with status `PAID`. No rows stuck in `PENDING_PAYMENT`.

---

## Where to go next

- Use a graphical client → [`11-POSTMAN-GUIDE.md`](11-POSTMAN-GUIDE.md)
- Stuck on a step → [`12-TROUBLESHOOTING.md`](12-TROUBLESHOOTING.md)
