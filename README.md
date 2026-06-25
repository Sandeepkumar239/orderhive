# OrderHive

> Event-driven order orchestration platform built on **Spring Boot 3 + Kafka + Postgres**, demonstrating production-grade distributed-systems patterns: **Saga**, **Transactional Outbox**, **idempotency**, **DLQ + replay**, and end-to-end **distributed tracing**.

[![Build](https://img.shields.io/badge/build-passing-brightgreen)]() [![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE) [![Java](https://img.shields.io/badge/java-17-orange)]() [![Spring Boot](https://img.shields.io/badge/spring--boot-3.3-brightgreen)]()

---

## 📚 Full documentation

The complete, beginner-friendly docs live under **[`docs/`](docs/README.md)** — each topic in its own small file:

| You want to... | Read |
|---|---|
| Understand what this project does | [`docs/01-WHAT-IS-ORDERHIVE.md`](docs/01-WHAT-IS-ORDERHIVE.md) |
| See the end-to-end flow in plain English | [`docs/02-HOW-IT-WORKS.md`](docs/02-HOW-IT-WORKS.md) |
| Know every technology used and why | [`docs/03-TECH-STACK.md`](docs/03-TECH-STACK.md) |
| Install prerequisites on your laptop | [`docs/04-PREREQUISITES.md`](docs/04-PREREQUISITES.md) |
| **Clone, build, and run it step-by-step** | **[`docs/05-RUNNING-THE-PROJECT.md`](docs/05-RUNNING-THE-PROJECT.md)** |
| See the features list | [`docs/06-FEATURES.md`](docs/06-FEATURES.md) |
| Know when to use this pattern | [`docs/07-USE-CASES.md`](docs/07-USE-CASES.md) |
| Look up every HTTP endpoint | [`docs/08-API-REFERENCE.md`](docs/08-API-REFERENCE.md) |
| Run the tests | [`docs/09-TESTING-GUIDE.md`](docs/09-TESTING-GUIDE.md) |
| Get a copy-paste list of manual scenarios | [`docs/10-TEST-CASES.md`](docs/10-TEST-CASES.md) |
| Use the included Postman collection | [`docs/11-POSTMAN-GUIDE.md`](docs/11-POSTMAN-GUIDE.md) |
| Debug when something breaks | [`docs/12-TROUBLESHOOTING.md`](docs/12-TROUBLESHOOTING.md) |

Index page: [`docs/README.md`](docs/README.md).

---

## Why this exists

Real e-commerce / telecom-style backends must coordinate work across multiple services that each own their own database. This project shows — with working code, not slides — how to do that **safely**:

- No dual-write bugs (Transactional Outbox + Debezium CDC)
- No lost or duplicated work (Idempotency keys + at-least-once delivery)
- No silent failures (DLQ + admin replay endpoint)
- No mystery latency (OpenTelemetry → Tempo / Loki / Prometheus / Grafana)
- No "works on my machine" (Docker Compose, Testcontainers, Helm chart, CI)

## Architecture (high level)

```
                   ┌──────────────────────────────────────────┐
   POST /orders ──▶│  order-service  (Postgres + outbox)      │──┐
                   └────────────┬─────────────────────────────┘  │
                                │ OrderCreated                   │
                                ▼                                │
                          ┌──────────┐                           │
                          │  Kafka   │◀──── PaymentAuthorized ───┤
                          │ (KRaft)  │       PaymentFailed       │
                          │          │◀──── StockReserved ───────┤
                          │          │       OutOfStock          │
                          │          │◀──── ShipmentDispatched ──┘
                          └────┬─────┘
                               │  (fan-out)
       ┌───────────────────────┼────────────────────────┬─────────────────────┐
       ▼                       ▼                        ▼                     ▼
┌──────────────┐      ┌────────────────┐      ┌────────────────┐      ┌──────────────────┐
│payment-svc   │      │inventory-svc   │      │shipping-svc    │      │notification-svc  │
│(Postgres)    │      │(Postgres)      │      │(Postgres)      │      │(stateless, SMTP) │
└──────────────┘      └────────────────┘      └────────────────┘      └──────────────────┘
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for sequence diagrams, saga state machine, and failure-mode walkthroughs.

## Tech stack

| Concern | Choice |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.3 |
| Build | Maven (multi-module) |
| Messaging | Apache Kafka (KRaft mode, single broker in dev) |
| CDC (Week 2) | Debezium Postgres connector via Kafka Connect |
| Datastore | PostgreSQL 16 (one schema per service) |
| Cache / idempotency | Valkey 7 (Redis-compatible, fully OSS) |
| Schema registry (optional) | Apicurio Registry |
| Auth | Static JWT in dev → Keycloak in `auth` profile |
| Resilience | Resilience4j (retry, circuit breaker, bulkhead) |
| Observability | OpenTelemetry + Prometheus + Grafana + Tempo + Loki |
| Migrations | Flyway |
| Testing | JUnit 5, Testcontainers, Spring Cloud Contract |
| Container | Docker, Docker Compose (profiles) |
| Orchestration | Helm chart for kind/minikube |
| CI | GitHub Actions (build, test, Trivy scan, push to GHCR) |
| Load testing | k6 |

Everything in this stack is **free and open source**. See [`docs/LICENSING.md`](docs/LICENSING.md) for the full audit.

## Quickstart

### Prerequisites

- Java 17 (Temurin recommended)
- Docker 24+ with Compose v2
- Git
- ~4 GB RAM free for the slim dev stack

Maven is **not** required — the project ships with the Maven Wrapper (`./mvnw` / `mvnw.cmd`).

Full per-OS install instructions: [`docs/04-PREREQUISITES.md`](docs/04-PREREQUISITES.md).

### Run the slim dev stack (low memory)

```bash
# Brings up Kafka + Postgres + Apicurio only (~1.5 GB)
docker compose --profile core up -d

# Build all services (use mvnw.cmd on Windows PowerShell)
./mvnw clean package -DskipTests

# Run order-service from the IDE / CLI (low RAM)
./mvnw -pl order-service spring-boot:run

# In another terminal:
./mvnw -pl payment-service spring-boot:run
```

### Run the full stack (containerised)

```bash
# ~3 GB total — close Chrome first on 8 GB machines
docker compose --profile core --profile app up -d
```

### Smoke test: place an order

```bash
curl -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 11111111-1111-1111-1111-111111111111' \
  -d '{
    "customerId": "cust-001",
    "items": [
      { "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 }
    ]
  }'
```

You should see the order returned in `PENDING_PAYMENT` status. Within a few seconds (payment-service consumes the `OrderCreated` event), the status will flip to `PAID`. Tail logs to watch the event flow:

```bash
docker compose logs -f order-service payment-service
```

### Run the observability stack (optional)

```bash
docker compose --profile obs up -d
# Grafana:    http://localhost:3000  (admin / admin)
# Prometheus: http://localhost:9090
# Apicurio:   http://localhost:8090
```

## Project structure

```
orderhive/
├── pom.xml                        # parent Maven POM
├── events-lib/                    # shared event DTOs + topic constants
├── order-service/                 # owns Order aggregate, /api/orders
├── payment-service/               # consumes OrderCreated, simulates payment
├── inventory-service/             # consumes OrderCreated, reserves stock
├── shipping-service/              # consumes inventory + payment success
├── notification-service/          # consumes terminal-state events, sends email
├── docker/                        # docker-compose, Postgres init, Prometheus config
├── .github/workflows/             # CI: build, test, container scan
└── docs/                          # architecture, ADRs, runbooks
```

## Roadmap

- [x] **Week 1** – Multi-module skeleton, choreography-based happy path (`order` ↔ `payment`)
- [ ] **Week 2** – Transactional Outbox + Debezium CDC, idempotency, full 5-service fan-out
- [ ] **Week 3** – DLQ + replay, OpenTelemetry traces, Grafana RED dashboards, circuit breakers
- [ ] **Week 4** – Saga orchestrator mode, Helm chart, KEDA autoscaling, k6 load test results

## License

Apache License 2.0. See [`LICENSE`](LICENSE).
