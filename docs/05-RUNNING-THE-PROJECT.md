# 05 — Running the project (step by step)

Follow these steps in order. **You should have a working order flow in about 5–10 minutes** the first time (most of which is Docker downloading images).

> **Before you start**, make sure you've installed Java 17, Docker Desktop, and Git — see [`04-PREREQUISITES.md`](04-PREREQUISITES.md).

---

## Step 1 — Clone the repository

Open a terminal (PowerShell on Windows, Terminal on Mac/Linux) and run:

```bash
git clone https://github.com/<your-fork-or-the-original>/orderhive.git
cd orderhive
```

You should now see files like `pom.xml`, `docker-compose.yml`, and folders like `order-service/`, `payment-service/`, etc.

---

## Step 2 — Make sure Docker is running

- **Windows / Mac**: open Docker Desktop, wait until the whale icon stops animating.
- **Linux**: `sudo systemctl status docker` should say `active (running)`.

Quick sanity check:

```bash
docker info
```

If you see your daemon details (Server Version, Storage Driver, etc.), you're good. If you see "Cannot connect to the Docker daemon", start Docker Desktop first.

---

## Step 3 — Build the project

This compiles all 6 modules, runs the unit tests, and produces 5 fat-JAR files (one per service) under each `*/target/` folder.

**Windows (PowerShell):**

```powershell
.\mvnw.cmd -B -ntp clean package
```

**macOS / Linux:**

```bash
./mvnw -B -ntp clean package
```

Expected last lines:

```
[INFO] BUILD SUCCESS
[INFO] Total time:  XX s
```

If you see `Tests run: 2, Failures: 0, Errors: 0` — that's the order-service unit tests passing.

> **First time only**: this step takes a few minutes because Maven downloads ~200 MB of dependencies. Subsequent builds are much faster (~30 seconds).

---

## Step 4 — Start the whole stack

This brings up Postgres, Kafka, Apicurio (a registry), MailHog (fake email), and the **5 Spring Boot services** — all in Docker.

```bash
docker compose --profile core --profile app up -d --build
```

What `--profile` flags do:

| profile | Brings up |
|---|---|
| `core` | Postgres + Kafka + Apicurio (the "infrastructure") |
| `app`  | The 5 OrderHive services + MailHog |
| `cdc`  | Kafka Connect + Debezium (Week 2 feature) |
| `obs`  | Prometheus + Grafana (optional dashboards) |
| `auth` | Keycloak (optional, Week 3+) |

The first time you run this, Docker has to pull ~3 GB of base images. That can take 5–10 minutes. Subsequent runs are nearly instant.

When it finishes, run:

```bash
docker compose ps
```

You should see **9 containers** and every service line should say **`(healthy)`**:

```
NAME                             STATUS                      PORTS
orderhive-apicurio               Up                          0.0.0.0:8090->8080/tcp
orderhive-inventory-service      Up (healthy)                0.0.0.0:8083->8083/tcp
orderhive-kafka                  Up (healthy)                0.0.0.0:9092->9092/tcp
orderhive-mailhog                Up                          0.0.0.0:8025->8025/tcp
orderhive-notification-service   Up (healthy)                0.0.0.0:8085->8085/tcp
orderhive-order-service          Up (healthy)                0.0.0.0:8081->8081/tcp
orderhive-payment-service        Up (healthy)                0.0.0.0:8082->8082/tcp
orderhive-postgres               Up (healthy)                0.0.0.0:5432->5432/tcp
orderhive-shipping-service       Up (healthy)                0.0.0.0:8084->8084/tcp
```

If anything says `unhealthy` or `restarting`, wait ~30 seconds and re-check. If still bad, see [`12-TROUBLESHOOTING.md`](12-TROUBLESHOOTING.md).

---

## Step 5 — Place your first order

Pick whichever client you prefer:

### Option A — curl (works everywhere)

**macOS / Linux:**

```bash
curl -i -X POST http://localhost:8081/api/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 11111111-1111-1111-1111-111111111111' \
  -d '{
    "customerId": "cust-001",
    "items": [{ "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 }]
  }'
```

**Windows PowerShell:**

```powershell
$body = '{"customerId":"cust-001","items":[{"sku":"BOOK-42","quantity":2,"unitPriceCents":1599}]}'
Invoke-RestMethod -Method POST -Uri http://localhost:8081/api/orders `
  -ContentType 'application/json' `
  -Headers @{'Idempotency-Key'='11111111-1111-1111-1111-111111111111'} `
  -Body $body
```

You should immediately get back a JSON with `"status": "PENDING_PAYMENT"` and a UUID `orderId`.

**Copy that orderId.** You'll use it in the next step.

### Option B — Postman

Import the collection in `docs/postman/OrderHive.postman_collection.json` — see [`11-POSTMAN-GUIDE.md`](11-POSTMAN-GUIDE.md).

---

## Step 6 — Wait ~2 seconds, then fetch the order

```bash
# curl version
curl http://localhost:8081/api/orders/<paste-orderId-here>
```

```powershell
# PowerShell version
Invoke-RestMethod -Method GET -Uri "http://localhost:8081/api/orders/<paste-orderId-here>"
```

You should now see **`"status": "PAID"`** — that means the entire choreography (order → outbox → Kafka → payment-service → PaymentAuthorized → back to order-service → flip status) worked.

---

## Step 7 — Peek at the choreography in the logs (optional, fun)

```bash
docker logs orderhive-order-service       --tail 50
docker logs orderhive-payment-service     --tail 30
docker logs orderhive-inventory-service   --tail 10
docker logs orderhive-shipping-service    --tail 10
docker logs orderhive-notification-service --tail 10
```

You'll see lines like:

```
Order placed orderId=... total=3198 USD items=1
Draining 1 outbox events
Received OrderCreated orderId=... amount=3198 USD
Payment AUTHORIZED orderId=... auth=AUTH-XXXXXX
Received PaymentAuthorized orderId=... amount=3198
Order marked PAID orderId=...
```

---

## Step 8 — Stop the stack when you're done

**Just stop containers (data preserved for next run):**

```bash
docker compose --profile core --profile app down
```

**Stop AND wipe all data (start over from scratch next time):**

```bash
docker compose --profile core --profile app down -v
```

The `-v` flag removes the Postgres and Kafka data volumes too.

---

## What about the optional stuff?

### Add Prometheus + Grafana dashboards

```bash
docker compose --profile obs up -d
```

Then open:
- Prometheus: <http://localhost:9090>
- Grafana: <http://localhost:3000> (login `admin / admin`)

### See the OpenAPI / Swagger UI

Once `order-service` is up, open <http://localhost:8081/swagger-ui.html> in your browser.

### See pretend "emails" sent by notification-service

Open <http://localhost:8025> — that's MailHog's web inbox. (Today the notification service only logs and doesn't send mail; this will be enabled in Week 2.)

---

## Where to go next

- Try more scenarios → [`10-TEST-CASES.md`](10-TEST-CASES.md)
- Use Postman → [`11-POSTMAN-GUIDE.md`](11-POSTMAN-GUIDE.md)
- Stuck? → [`12-TROUBLESHOOTING.md`](12-TROUBLESHOOTING.md)
