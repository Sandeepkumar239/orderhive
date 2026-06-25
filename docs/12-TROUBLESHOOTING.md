# 12 — Troubleshooting

If something isn't working, find the symptom below and try the fix in order.

---

## A. Setup / build problems

### A1. `mvnw : The term 'mvnw' is not recognized` (Windows PowerShell)

You forgot the `.\` prefix in PowerShell.

```powershell
.\mvnw.cmd -B -ntp clean package
```

On macOS/Linux it's `./mvnw clean package` (with `./`).

### A2. `mvnw: Permission denied` (Linux/Mac)

Make it executable once:

```bash
chmod +x mvnw
./mvnw clean package
```

### A3. `mvnw` downloads from a corporate URL and fails

The Maven Wrapper's `distributionUrl` was overridden by your corporate Maven settings.

Open `.mvn/wrapper/maven-wrapper.properties` — it should say:

```
distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip
```

If it points anywhere else, fix it back to the public URL.

### A4. `mvn test` fails on `OrderServiceTest`

Most likely cause: the test is using `verify(orderRepo).save(...)` (old API) but the service now uses `saveAndFlush(...)`. Pull the latest `main` — both should be in sync.

### A5. Build error: `release version 17 not supported`

Your `java -version` is older than 17. Install Java 17 (see [`04-PREREQUISITES.md`](04-PREREQUISITES.md)). On systems with multiple JDKs:

```bash
# Linux/Mac
export JAVA_HOME=/path/to/jdk-17
export PATH=$JAVA_HOME/bin:$PATH

# Windows PowerShell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.x"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

---

## B. Docker / Compose problems

### B1. `Cannot connect to the Docker daemon`

- **Windows / Mac**: open Docker Desktop and wait for the whale icon to settle.
- **Linux**: `sudo systemctl start docker`; if you'd rather not use `sudo` for every command, add yourself to the docker group: `sudo usermod -aG docker $USER` then log out + back in.

### B2. `port is already allocated` (e.g. 5432, 8081, 9092)

Something else on your machine is using one of these ports:

| Port | Used by |
|---|---|
| 5432 | another Postgres |
| 9092 | another Kafka or KRaft |
| 8025 | another MailHog |
| 8081–8085 | one of OrderHive's services or another local app |
| 8090 | Apicurio |
| 9090, 3000 | Prometheus / Grafana (if `obs` profile is enabled) |

Either stop the conflicting process, or change the host-side port in `docker-compose.yml`. E.g. change `"8081:8081"` → `"18081:8081"` and adjust your curl/Postman base URL.

### B3. A service container is `unhealthy` / `restarting`

```bash
docker logs orderhive-<service-name> --tail 100
```

Most common reasons:
- **Postgres not ready yet** — wait 30 seconds, services have a retry. If still failing after 1 minute, see B4.
- **Kafka not reachable** — see B5.
- **Migration failed** — Flyway error in the log. Often caused by an old DB volume that doesn't match the current schema. Fix with a full wipe (see C2).

### B4. Postgres unhealthy

```bash
docker logs orderhive-postgres --tail 50
```

Often a permission issue with the volume on Linux. The simplest fix is to wipe and start fresh:

```bash
docker compose --profile core --profile app down -v
docker compose --profile core --profile app up -d --build
```

### B5. Services can't reach Kafka

Symptoms: log lines like `Connection to node -1 (...) could not be established`, `Bootstrap broker localhost:9092 disconnected`.

Inside the Docker network the bootstrap address is `kafka:29092`, not `localhost:9092`. This is already set via the `KAFKA_BOOTSTRAP_SERVERS` env in `docker-compose.yml`. If you've edited that file, double-check it still says:

```yaml
KAFKA_BOOTSTRAP_SERVERS: kafka:29092
```

For host-side tools (kcat, Postman tests) use `localhost:9092` instead.

---

## C. "I ran it but it doesn't work"

### C1. Order is stuck in `PENDING_PAYMENT`

After a fresh start, the choreography should flip it to `PAID` within ~2 seconds. If it's still `PENDING_PAYMENT` 30 seconds later:

**Check 1 — Are all 5 services up and healthy?**

```bash
docker compose ps
```

All 5 OrderHive services should be `(healthy)`. If any are missing or unhealthy, see section B.

**Check 2 — Did the OrderCreated event actually publish?**

```bash
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT id, topic, published_at FROM outbox_event ORDER BY id DESC LIMIT 5"
```

- `published_at = NULL` → outbox publisher hasn't sent it. Check `docker logs orderhive-order-service --tail 100` for errors. The publisher runs every 1 second.
- `published_at` set → the event made it to Kafka. Move to Check 3.

**Check 3 — Did payment-service consume it?**

```bash
docker logs orderhive-payment-service --tail 50
```

Look for `Received OrderCreated orderId=...`. If you don't see it:

```bash
docker exec orderhive-kafka /opt/kafka/bin/kafka-consumer-groups.sh \
  --bootstrap-server localhost:9092 --describe --group payment-service
```

The `LAG` column should be 0 or very small. If it's high (>10) the consumer is falling behind — check resources or restart payment-service.

**Check 4 — Did payment-service publish PaymentAuthorized?**

```bash
docker exec orderhive-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 \
  --topic payments.PaymentAuthorized \
  --from-beginning --max-messages 5
```

If you see your order's event there, but order-service didn't act on it, check:

```bash
docker logs orderhive-order-service --tail 100 | grep PaymentAuthorized
```

The typical fix here is to make sure `value-deserializer` in `order-service/application.yml` is `StringDeserializer` (it should already be — this was the original bug we hit and fixed).

### C2. Database is in a weird state — start completely over

The nuclear reset:

```bash
docker compose --profile core --profile app down -v
docker system prune -f       # optional, also clean dangling images
docker compose --profile core --profile app up -d --build
```

The `-v` deletes the Postgres and Kafka volumes, so all your old orders, processed events, and Kafka topics are gone.

### C3. `405 Method Not Allowed` or `404` for `/api/orders`

You're hitting the wrong service. The orders API is on **order-service**, port **8081**. The other ports (8082–8085) are for internal services and only expose `/actuator/*`.

### C4. `400 Bad Request` on a request I think is valid

Read the `message` field of the response — it tells you exactly which field failed. Common causes:
- `currency` must be exactly 3 characters (e.g. `USD`, not `DOLLARS`).
- `quantity` must be ≥ 1.
- `items` must be a non-empty array.

---

## D. Kafka deep-dive commands

These all run **inside** the Kafka container — copy/paste as-is.

```bash
# List all topics
docker exec orderhive-kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 --list

# Describe one topic (partition count, leader, ISR)
docker exec orderhive-kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 \
  --describe --topic orders.OrderCreated

# List all consumer groups
docker exec orderhive-kafka /opt/kafka/bin/kafka-consumer-groups.sh \
  --bootstrap-server localhost:9092 --list

# Describe a consumer group (shows lag per partition)
docker exec orderhive-kafka /opt/kafka/bin/kafka-consumer-groups.sh \
  --bootstrap-server localhost:9092 \
  --describe --group payment-service

# Read every message ever sent to a topic
docker exec orderhive-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 \
  --topic orders.OrderCreated \
  --from-beginning --max-messages 10
```

---

## E. Database deep-dive commands

```bash
# Orders
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT id, status, total_cents, created_at, updated_at FROM orders ORDER BY created_at DESC LIMIT 10"

# Outbox
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT id, event_type, topic, published_at FROM outbox_event ORDER BY id DESC LIMIT 10"

# Idempotency keys
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT key, response_status, created_at, expires_at FROM idempotency_key ORDER BY created_at DESC LIMIT 5"

# Payments
docker exec orderhive-postgres psql -U orderhive -d orderhive_payments \
  -c "SELECT id, order_id, status, authorization_code FROM payment ORDER BY id DESC LIMIT 10"

# Processed events ledger (any service)
docker exec orderhive-postgres psql -U orderhive -d orderhive_orders \
  -c "SELECT event_id, consumer_group, processed_at FROM processed_event ORDER BY processed_at DESC LIMIT 10"
```

To open an interactive shell:

```bash
docker exec -it orderhive-postgres psql -U orderhive -d orderhive_orders
```

(`\dt` for tables, `\d orders` for schema, `\q` to quit.)

---

## F. Still stuck? Capture this before asking for help

Run all five and paste the output:

```bash
docker compose ps
docker logs orderhive-order-service       --tail 200
docker logs orderhive-payment-service     --tail 200
docker logs orderhive-postgres            --tail 50
docker logs orderhive-kafka               --tail 50
```

Plus the exact `curl` (or Postman request) that misbehaved and the response you got.

---

## Where to go next

Hopefully back to working code. If you fixed something subtle that isn't in this guide, please PR an entry here.
