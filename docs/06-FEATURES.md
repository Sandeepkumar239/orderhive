# 06 — Features

A plain-English tour of the important features OrderHive ships with today.

---

## 1. Place an order via REST

`POST /api/orders` accepts a JSON body with a customer, a currency, and an array of line items. You get back a 201 with the generated order ID, status, total, and timestamps. (Full request/response in [`08-API-REFERENCE.md`](08-API-REFERENCE.md).)

The endpoint enforces validation: empty customers, negative quantities, currencies of the wrong length, etc., are all rejected with a clean 400 envelope rather than a stack trace.

---

## 2. Idempotency keys (no double-charging)

Every `POST /api/orders` accepts an `Idempotency-Key` header. The order-service stores the key together with a hash of the request body and the cached HTTP response.

If you send the same `Idempotency-Key`:

- **With the same body** → the cached response is replayed. No second order. No second charge.
- **With a different body** → the request is rejected with 409 Conflict.

This is the same pattern Stripe, Square, and most modern payment APIs use.

---

## 3. Transactional Outbox (zero lost events)

When you place an order, two rows are written in the **same** database transaction:

1. The `orders` row (status `PENDING_PAYMENT`).
2. An `outbox_event` row that contains the `OrderCreated` event JSON.

A background scheduler (`OutboxPublisher`) polls the outbox every second, sends pending rows to Kafka, and marks them published.

This makes it **impossible** for an order to be saved while its event silently fails to publish — the classic split-brain bug of naive event-driven systems.

---

## 4. Event-driven choreography over Kafka

There are 6 named Kafka topics, each pre-provisioned with 3 partitions. Services never call each other over HTTP — they only **publish** and **react to** events on these topics. Topic creation is centralized in `events-lib/KafkaTopicsConfig.java` so every service agrees on the partition count, and broker-side auto-creation is **disabled** to prevent the classic 1-partition-by-default race condition.

### What's wired in code **today** (Week 1)

| Topic | Producer | Subscribers (what they actually do) |
|---|---|---|
| `orders.OrderCreated` | **order-service** (via outbox) | **payment-service** (runs mock payment, then publishes PaymentAuthorized or PaymentFailed) · **inventory-service** (logs only) |
| `payments.PaymentAuthorized` | **payment-service** | **order-service** (sets status=PAID) · **shipping-service** (logs only) · **notification-service** (logs only) |
| `payments.PaymentFailed` | **payment-service** | **order-service** (sets status=CANCELLED) · **notification-service** (logs only) |

So the *real* event flow today is just three topics: `OrderCreated → PaymentAuthorized | PaymentFailed → back to order-service`.

### What's provisioned but not yet produced (Week 2)

The remaining three topics exist (the broker knows about them and the partition count is fixed) so consumers can already subscribe; their producers are the next batch of work.

| Topic | Planned producer | Planned subscribers | Status today |
|---|---|---|---|
| `inventory.StockReserved` | inventory-service (after Week 2 stock logic) | shipping-service is already listening | No producer yet |
| `inventory.OutOfStock` | inventory-service (after Week 2 stock logic) | will be order-service + notification-service | No producer **and** no consumer yet |
| `shipping.ShipmentDispatched` | shipping-service (after Week 2 saga logic) | notification-service is already listening | No producer yet |

This split — provisioning all six topics now, then layering producers on later — is intentional: when Week 2 adds real stock logic, no consumer needs to be touched.

Adding a 6th *service* later means writing a single `@KafkaListener` — no existing service changes.

---

## 5. Idempotent consumers (handles Kafka duplicates safely)

Kafka guarantees "at-least-once" delivery — the same event can be redelivered after a crash, a restart, or a rebalance. To stay correct, the consumers in OrderHive that actually mutate state follow this pattern:

1. Read the event.
2. Check the `processed_event` table in their own database for that event ID.
3. If found → silently skip (it's a duplicate).
4. If not found → do the work, **then** insert into `processed_event` in the same transaction.

Each service has its own ledger in its own database, so there's no shared point of failure.

Today the dedup check is implemented in **`order-service`** (consumes `PaymentAuthorized` / `PaymentFailed`) and **`payment-service`** (consumes `OrderCreated`). The three skeleton consumers (inventory, shipping, notification) only log right now — when Week 2 makes them do real work, they'll gain the same check.

---

## 6. One database per service (proper microservice isolation)

Each **stateful** service owns its own Postgres database:

- `orderhive_orders` (order-service)
- `orderhive_payments` (payment-service)
- `orderhive_inventory` (inventory-service)
- `orderhive_shipping` (shipping-service)

`notification-service` is **stateless** — it just consumes events and (eventually) sends emails, so it doesn't need a database.

They share one Postgres instance for laptop simplicity, but logically and operationally each database is independent. A service can **never** read another service's tables — communication is event-only.

---

## 7. Database migrations with Flyway (no manual SQL)

The first time each service starts, Flyway runs the SQL files under its `db/migration/` folder in order. No "I forgot to update staging" disasters.

Each migration is forward-only and tracked in a `flyway_schema_history` table.

---

## 8. Health checks for every container

Every Spring Boot service exposes:

```
GET /actuator/health
```

…which checks the JVM, the database, the Kafka connection, and disk space. Docker Compose uses this as its container healthcheck, so `docker compose ps` shows `(healthy)` once the service is truly ready (not just "the process started").

---

## 9. Prometheus metrics (out of the box)

Every service exposes `GET /actuator/prometheus`. Out of the box you get JVM, HTTP, Kafka client, and HikariCP connection-pool metrics.

The order-service additionally publishes two custom business metrics:

- `orderhive_outbox_published_total` — how many outbox events we've successfully sent.
- `orderhive_outbox_failed_total` — how many publish attempts have failed.

Flip on the `obs` profile (`docker compose --profile obs up -d`) to scrape them with Prometheus and visualize in Grafana.

---

## 10. OpenAPI / Swagger UI

The order-service ships SpringDoc OpenAPI. Once it's up, browse to <http://localhost:8081/swagger-ui.html> for an interactive page where you can read every endpoint, see its schemas, and even fire requests from the browser.

The raw spec is at <http://localhost:8081/v3/api-docs>.

---

## 11. CI pipeline with image scanning

`.github/workflows/ci.yml` runs on every PR:

- Builds all 6 modules with Maven on JDK 17.
- Uploads test reports.
- On `main`: builds Docker images for all 5 services, scans them with **Trivy** for HIGH/CRITICAL CVEs, and pushes them to GitHub Container Registry (`ghcr.io/...`) tagged with both the commit SHA and `latest`.

---

## 12. Single-command local environment

```bash
docker compose --profile core --profile app up -d --build
```

…brings up 9 containers (5 services + Postgres + Kafka + Apicurio + MailHog) on a fresh laptop in about 1 minute (after images are pulled). Five profiles let you cherry-pick subsets:

| Profile | Adds |
|---|---|
| `core` | Postgres, Kafka, Apicurio |
| `app`  | The 5 OrderHive services + MailHog |
| `cdc`  | Kafka Connect + Debezium (Week 2 feature) |
| `obs`  | Prometheus + Grafana |
| `auth` | Keycloak (Week 3+) |

---

## 13. Maven wrapper (no Maven install required)

`./mvnw` and `mvnw.cmd` are committed to the repo, so anyone who clones the project only needs Java 17 — Maven downloads itself, pinned to the exact version we use in CI.

---

## What's planned but **not** here yet

(Don't expect these today.)

| Coming in | Feature |
|---|---|
| Week 2 | Real inventory stock reservation + StockReserved/OutOfStock events |
| Week 2 | Real notifications via SMTP (MailHog) |
| Week 2 | Debezium CDC outbox publisher (true zero-poll) |
| Week 2 | Testcontainers integration tests |
| Week 3 | DLQ topics + retry policy |
| Week 3 | Keycloak OAuth2/OIDC on every endpoint |
| Week 4 | Helm chart + Kubernetes manifests |
| Week 4 | k6 load tests + Grafana dashboards |

See the [`ARCHITECTURE.md`](../ARCHITECTURE.md) roadmap section for the full picture.

---

## Where to go next

- Real-world scenarios where this matters → [`07-USE-CASES.md`](07-USE-CASES.md)
- The HTTP API reference → [`08-API-REFERENCE.md`](08-API-REFERENCE.md)
