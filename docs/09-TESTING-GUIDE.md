# 09 — Testing guide

OrderHive has two kinds of tests today:

1. **Unit tests** — written in Java, run instantly without Docker, do not need a database or Kafka. Live under `*/src/test/java/`.
2. **Live "smoke tests"** — you actually run the stack and fire HTTP requests at it. These are what we use to prove the choreography end-to-end works.

There are no integration tests using Testcontainers **yet** (planned for Week 2 of the roadmap) — but the dependencies are already on the classpath, so they're easy to add.

---

## 1. Run the unit tests

From the project root:

**Windows:**

```powershell
.\mvnw.cmd test
```

**macOS / Linux:**

```bash
./mvnw test
```

Expected output (last lines):

```
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

The two passing tests live in [`order-service/src/test/java/com/orderhive/order/OrderServiceTest.java`](../order-service/src/test/java/com/orderhive/order/OrderServiceTest.java):

1. `placeOrder_persistsOrderAndOutboxEvent` — verifies that placing an order saves an `Order` row **and** an `OutboxEvent` row in the same transaction, with the right topic name and event payload.
2. `placeOrder_idempotencyHitShortCircuits` — verifies that POSTing twice with the same `Idempotency-Key` only saves the order once and returns the cached response.

### Run just one module's tests

```bash
./mvnw -pl order-service test
```

### Run just one test class / method

```bash
./mvnw -pl order-service test -Dtest=OrderServiceTest
./mvnw -pl order-service test -Dtest=OrderServiceTest#placeOrder_persistsOrderAndOutboxEvent
```

---

## 2. The live smoke test (the important one)

This is the manual end-to-end test that proves **the whole system actually works as advertised**.

### 2.1 Bring up the stack

```bash
docker compose --profile core --profile app up -d --build
docker compose ps                # confirm all 9 containers, all healthy
```

(See [`05-RUNNING-THE-PROJECT.md`](05-RUNNING-THE-PROJECT.md) for the full play-by-play.)

### 2.2 Place an order

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 11111111-1111-1111-1111-111111111111' \
  -d '{
    "customerId": "cust-001",
    "items": [{ "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 }]
  }'
```

**Pass criterion**: HTTP `201 Created`, response body has `"status": "PENDING_PAYMENT"` and a UUID `orderId`.

### 2.3 Wait 2 seconds, fetch the order

```bash
curl http://localhost:8081/api/orders/<orderId-from-step-2.2>
```

**Pass criterion**: response body has `"status": "PAID"`. `updatedAt` is **later** than `createdAt`.

If you get `PAID` — the entire transactional outbox → Kafka → payment → idempotent return path works. **The project is functional end-to-end.**

### 2.4 Tear down

```bash
docker compose --profile core --profile app down
# add -v if you want to wipe Postgres + Kafka data
```

---

## 3. The exhaustive list of scenarios to manually test

See [`10-TEST-CASES.md`](10-TEST-CASES.md). It has all the important cases (idempotency, validation errors, 404, decline path, etc.) with the exact request you should send and the exact response you should get back.

---

## 4. Using the Postman collection

If you'd rather click than type, we ship a Postman collection that has every important scenario pre-built. See [`11-POSTMAN-GUIDE.md`](11-POSTMAN-GUIDE.md).

---

## 5. Continuous Integration

Every push to `main` and every pull request triggers the GitHub Actions pipeline in [`.github/workflows/ci.yml`](../.github/workflows/ci.yml):

| Job | What it does |
|---|---|
| `build-and-test` | Runs `mvn verify` on JDK 17, uploads test reports |
| `container-scan` (on push to main) | Builds all 5 service images, scans them with Trivy (HIGH/CRITICAL CVEs), pushes to GHCR with both `:sha` and `:latest` tags |

You can see the green/red status on any PR — that's the same `mvn verify` you ran locally.

---

## What's coming next (testing roadmap)

| Status | Test type | Where it'll live |
|---|---|---|
| Week 2 | Testcontainers integration test that spins up real Postgres + Kafka, places an order, asserts `PAID` | `order-service/src/test/java/.../IT` |
| Week 3 | Contract tests with Spring Cloud Contract on the event schemas | `events-lib/src/test/contracts/` |
| Week 4 | k6 load test, results published to Grafana | `k6/` |

---

## Where to go next

- The big list of manual test cases → [`10-TEST-CASES.md`](10-TEST-CASES.md)
- Postman walkthrough → [`11-POSTMAN-GUIDE.md`](11-POSTMAN-GUIDE.md)
- Stuck? → [`12-TROUBLESHOOTING.md`](12-TROUBLESHOOTING.md)
