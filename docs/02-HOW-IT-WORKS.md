# 02 — How it works (end-to-end flow)

This document tells the story of **what happens when you place an order**, step by step, in plain English. No prior knowledge of microservices or Kafka required.

---

## The cast of characters

Five tiny apps ("services") are running on your laptop. Think of them as five clerks in different rooms of an office:

| Service | Port | What it does |
|---|---|---|
| `order-service` | `8081` | The receptionist. The only one you talk to directly. Takes the order. |
| `payment-service` | `8082` | The cashier. Decides if your card is approved. |
| `inventory-service` | `8083` | The warehouse clerk. (Today only logs — in Week 2 will reserve stock.) |
| `shipping-service` | `8084` | The mailroom. (Today only logs — in Week 2 will create shipments.) |
| `notification-service` | `8085` | The customer-service clerk. (Today only logs — in Week 2 will send emails via MailHog.) |

They don't talk to each other directly. Instead they shout messages onto a **bulletin board** called **Kafka**, and anyone interested picks them up.

Each one has its own filing cabinet (its own Postgres database). They never read each other's filing cabinets — that's the rule.

---

## The full happy path, scene by scene

### Scene 1 — You click "Buy"

You send this HTTP request to the receptionist (`order-service` on port 8081):

```
POST /api/orders
Idempotency-Key: 11111111-1111-1111-1111-111111111111

{
  "customerId": "cust-001",
  "items": [ { "sku": "BOOK-42", "quantity": 2, "unitPriceCents": 1599 } ]
}
```

The `Idempotency-Key` is your "I am NOT pressing the button twice on purpose" promise. The receptionist uses it to detect double-clicks.

### Scene 2 — The receptionist takes the order

Inside a single, all-or-nothing database transaction, the order-service:

1. Saves the order in the `orders` table with status `PENDING_PAYMENT`.
2. **Also** writes a copy of the "OrderCreated" message into a special table called `outbox_event`.
3. Records the idempotency key so the same request can't run twice.

**This is the secret sauce.** The order and the outbox row are saved **together** or **not at all**. There's no way the order is saved but the message is lost. This pattern is called the **Transactional Outbox**.

The receptionist replies to you with:

```json
{
  "orderId": "b31b...",
  "status": "PENDING_PAYMENT",
  ...
}
```

### Scene 3 — The mailroom worker drains the outbox

Every second, a tiny background thread inside the order-service called the `OutboxPublisher` does this:

1. Look at the `outbox_event` table.
2. For each row with `published_at = NULL`, send it onto the Kafka bulletin board.
3. Mark that row as published.

This is how the order's "OrderCreated" event makes it to Kafka **reliably** — without ever risking a "saved but not sent" situation.

### Scene 4 — Everyone reads the bulletin board

Three clerks have subscribed to `OrderCreated` messages:

- **The cashier (`payment-service`)** reads it, runs the (mock) payment, and posts a new message back: either `PaymentAuthorized` ✅ or `PaymentFailed` ❌.
- **The warehouse clerk (`inventory-service`)** logs that it would reserve stock (Week 2 will make this real).
- *(`shipping-service` doesn't react to `OrderCreated` directly; it waits for `PaymentAuthorized` + `StockReserved`.)*

Before doing any work, each clerk first checks a small ledger called `processed_event` in its own database:

> "Have I already handled this message before?"

If yes, it skips. If no, it does the work and writes the message ID into the ledger. **This is how we handle duplicates.** Kafka guarantees "at-least-once" delivery, which means the same message can arrive twice — so every consumer is built to recognize duplicates and silently skip them. This pattern is called **idempotent consumption**.

### Scene 5 — Payment authorized → back to the order

The cashier posts `PaymentAuthorized` onto the bulletin board.

- **The receptionist (`order-service`)** is subscribed to it. It reads the event, flips the order's status from `PENDING_PAYMENT` → `PAID`.
- **The mailroom (`shipping-service`)** logs that it has half of what it needs to ship (Week 2 will combine with `StockReserved`).
- **The customer-service desk (`notification-service`)** logs that it would email the customer.

### Scene 6 — You check back

You send:

```
GET /api/orders/b31b...
```

And you get back the order with `status: PAID`. The whole round trip from POST to PAID typically takes about **1 second** on a developer laptop.

---

## Picture this as a timeline

```
t=0.000s   POST /api/orders                            → returns 201 PENDING_PAYMENT
t=0.000s   order-service: orders row + outbox_event row written (one transaction)
t=0.300s   order-service OutboxPublisher: outbox → Kafka topic "orders.OrderCreated"
t=0.600s   inventory-service: [skeleton] would reserve stock
t=1.100s   payment-service: OrderCreated received → Payment AUTHORIZED → publishes PaymentAuthorized
t=1.400s   order-service: PaymentAuthorized received → orders.status = PAID
t=1.400s   shipping-service: [skeleton] payment authorized, waiting for StockReserved
t=1.500s   notification-service: [skeleton] would email customer
```

If you GET the order after t≈1.5s, it says `PAID`.

---

## Why is it built this way?

Because every shortcut has a horror story:

| Shortcut | Horror story | The pattern that saves you |
|---|---|---|
| Save order, then publish to Kafka | App crashes between the two → silent data loss | **Transactional Outbox** |
| Have payment-service call order-service directly via HTTP | If payment-service is down, order requests fail | **Async events on Kafka** |
| Trust that each message arrives exactly once | Network retries cause duplicate charges | **Idempotency keys + processed_event ledger** |
| All services share one big database | Schema changes break everyone, no real microservice boundary | **One database per service** |
| All services know each other's URLs | Adding service #6 = update 5 configs | **Pub-sub via Kafka topics** |

OrderHive demonstrates every one of those patterns with working code.

---

## Where to go next

- The actual technology behind each role → [`03-TECH-STACK.md`](03-TECH-STACK.md)
- The full list of clever features → [`06-FEATURES.md`](06-FEATURES.md)
- A more formal architecture diagram → [`../ARCHITECTURE.md`](../ARCHITECTURE.md)
