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

Each one has its own filing cabinet (its own Postgres database — except notification-service, which is stateless). They never read each other's filing cabinets — that's the rule.

### Who-talks-to-whom (today, Week 1)

This is the **ground truth** — every arrow below corresponds to actual code in the repo.

```
                       ┌─────────────────────────────┐
   HTTP POST  ───────▶ │  order-service  (port 8081) │ ─────────┐
                       └──────────────┬──────────────┘          │
                                      │                          │
                       PUBLISHES      ▼                          │
                              orders.OrderCreated                │
                                      │                          │
                       CONSUMED BY:   ▼                          │
                       ┌──────────────┴──────────────┐           │
                       ▼                              ▼          │
              payment-service                 inventory-service  │
                (port 8082)                      (port 8083)     │
              runs mock payment                  logs only       │
                       │                          (Week 2 will   │
                       │ PUBLISHES                 reserve stock │
                       ▼                           & publish     │
        payments.PaymentAuthorized                 StockReserved │
        OR  payments.PaymentFailed                 / OutOfStock) │
                       │                                         │
        CONSUMED BY:   ▼                                         │
        ┌──────────────┼────────────────┐                        │
        ▼              ▼                ▼                        │
 order-service   shipping-service   notification-service         │
 sets status =     logs only            logs only                │
   PAID  (auth)  (Week 2 will           (Week 2 will email       │
   CANCELLED     wait for                via MailHog)            │
   (failed)      StockReserved                                   │
                 too, then publish                               │
                 ShipmentDispatched)                             │
                                                                 │
        ◀────────────────────────────────────────────────────────┘
        (order-service reads PaymentAuthorized / PaymentFailed
         and updates its own orders.status — closing the loop)
```

In one sentence: **order-service** publishes `OrderCreated`. **payment-service** reacts and publishes `PaymentAuthorized` (or `PaymentFailed`). **order-service** reacts to that to flip the status to `PAID` (or `CANCELLED`). Everyone else watches the payment event and logs.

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

**Two** clerks have subscribed to `OrderCreated` messages:

- **The cashier (`payment-service`)** reads it, runs the (mock) payment, and posts a new message back: either `PaymentAuthorized` ✅ or `PaymentFailed` ❌.
- **The warehouse clerk (`inventory-service`)** logs that it would reserve stock (Week 2 will make this real and add `StockReserved` / `OutOfStock` events).

The two other services do **not** subscribe to `OrderCreated`:
- `shipping-service` waits for `PaymentAuthorized` (and, in Week 2, also `StockReserved`) before doing anything.
- `notification-service` waits for terminal-state events (`PaymentAuthorized`, `PaymentFailed`, `ShipmentDispatched`) and would email the customer.

Before doing any work, the two clerks that actually mutate state (`payment-service` and, in Scene 5, `order-service`) check a small ledger called `processed_event` in their own database:

> "Have I already handled this message before?"

If yes, they skip. If no, they do the work and write the message ID into the ledger — both in the same database transaction. **This is how we handle duplicates.** Kafka guarantees "at-least-once" delivery, which means the same message can arrive twice — so any consumer that does real work must be built to recognize duplicates and silently skip them. This pattern is called **idempotent consumption**.

> The three skeleton consumers (inventory / shipping / notification) don't check the ledger today because they only log — a duplicate just produces a duplicate log line. When Week 2 adds real side-effects (reserving stock, calling SMTP, etc.) they'll all gain the same dedup check.

### Scene 5 — Payment authorized → back to the order

The cashier posts `PaymentAuthorized` onto the bulletin board. **Three** clerks have subscribed to it:

- **The receptionist (`order-service`)** reads the event and flips the order's status from `PENDING_PAYMENT` → `PAID`. This is the bit you see in the API response.
- **The mailroom (`shipping-service`)** logs that it has half of what it needs to ship (Week 2 will combine with `StockReserved` to create a real shipment and publish `ShipmentDispatched`).
- **The customer-service desk (`notification-service`)** logs that it would email the customer "your payment went through" (Week 2 will actually deliver via MailHog).

(If the payment had been *declined*, `PaymentFailed` would fire instead. Then **order-service** marks the order `CANCELLED`, and **notification-service** logs "would email — payment failed". Shipping ignores `PaymentFailed`.)

### Scene 6 — You check back

You send:

```
GET /api/orders/b31b...
```

And you get back the order with `status: PAID`. The whole round trip from POST to PAID typically takes about **1 second** on a developer laptop.

---

## Picture this as a timeline

(Approximate. Times in ms on a developer laptop. The order of the *parallel* steps below — like which consumer picks up `OrderCreated` first — varies between runs.)

```
t=0       POST /api/orders                              → returns 201 PENDING_PAYMENT
          order-service: orders row + outbox_event row written (one transaction)

t≈300ms   order-service OutboxPublisher polls outbox  → sends to topic orders.OrderCreated

          ┌─ in parallel ────────────────────────────────────────────────────────┐
t≈400ms   │  inventory-service:  [skeleton] would reserve stock for orderId=...  │
t≈500ms   │  payment-service:    OrderCreated received → mock payment APPROVED   │
          │                      → sends PaymentAuthorized to topic              │
          └──────────────────────────────────────────────────────────────────────┘

          ┌─ in parallel (everyone subscribed to PaymentAuthorized) ─────────────┐
t≈600ms   │  order-service:        sets orders.status = PAID                     │
t≈600ms   │  shipping-service:     [skeleton] would await StockReserved          │
t≈600ms   │  notification-service: [skeleton] would email customer               │
          └──────────────────────────────────────────────────────────────────────┘
```

If you GET the order after t≈700ms, it says `PAID`. (We measured ~590ms on a typical run.)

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
