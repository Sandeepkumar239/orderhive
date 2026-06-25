# Architecture

## C4 — Context

OrderHive is consumed by a single "Storefront" client (mobile/web) that places orders through `order-service`. Everything downstream of the order is internal.

```mermaid
C4Context
    title OrderHive — System Context
    Person(customer, "Customer", "Places orders via storefront app")
    System(orderhive, "OrderHive", "Event-driven order orchestration platform")
    System_Ext(mail, "SMTP", "Email delivery (MailHog in dev)")
    Rel(customer, orderhive, "Places order", "HTTPS / JSON")
    Rel(orderhive, mail, "Sends order confirmation", "SMTP")
```

## C4 — Containers

```mermaid
flowchart LR
    Client[Storefront client] -->|POST /orders| OS[order-service]

    subgraph kafka [Apache Kafka]
        T1[orders.OrderCreated]
        T2[payments.PaymentAuthorized<br/>payments.PaymentFailed]
        T3[inventory.StockReserved<br/>inventory.OutOfStock]
        T4[shipping.ShipmentDispatched]
        DLQ[(DLQ topics)]
    end

    OS --> T1
    T1 --> PS[payment-service]
    T1 --> IS[inventory-service]
    PS --> T2
    IS --> T3
    T2 --> OS
    T2 --> SS[shipping-service]
    T3 --> SS
    T3 --> OS
    SS --> T4
    T4 --> NS[notification-service]
    T2 --> NS
    T3 --> NS

    OS <-->|JDBC| OSPG[(orders DB)]
    PS <-->|JDBC| PSPG[(payments DB)]
    IS <-->|JDBC| ISPG[(inventory DB)]
    SS <-->|JDBC| SSPG[(shipping DB)]
```

## Happy-path sequence

```mermaid
sequenceDiagram
    autonumber
    participant C as Customer
    participant O as order-service
    participant K as Kafka
    participant P as payment-service
    participant I as inventory-service
    participant S as shipping-service
    participant N as notification-service

    C->>O: POST /api/orders
    O->>O: persist Order (PENDING_PAYMENT)<br/>+ outbox row (OrderCreated)
    O-->>C: 201 Created (orderId)
    O->>K: OrderCreated (via outbox poller)
    K->>P: OrderCreated
    K->>I: OrderCreated
    P->>K: PaymentAuthorized
    I->>K: StockReserved
    K->>O: PaymentAuthorized → mark PAID
    K->>S: PaymentAuthorized + StockReserved
    S->>K: ShipmentDispatched
    K->>O: ShipmentDispatched → mark SHIPPED
    K->>N: ShipmentDispatched
    N->>N: send confirmation email
```

## Compensation paths

Failure mode 1 — payment declined:

```mermaid
sequenceDiagram
    autonumber
    participant O as order-service
    participant K as Kafka
    participant P as payment-service
    participant I as inventory-service

    O->>K: OrderCreated
    K->>P: OrderCreated
    K->>I: OrderCreated
    I->>K: StockReserved
    P->>K: PaymentFailed (insufficient funds)
    K->>I: PaymentFailed → release reservation
    K->>O: PaymentFailed → mark CANCELLED
```

Failure mode 2 — stock unavailable:

```mermaid
sequenceDiagram
    autonumber
    participant O as order-service
    participant K as Kafka
    participant P as payment-service
    participant I as inventory-service

    O->>K: OrderCreated
    K->>P: OrderCreated
    K->>I: OrderCreated
    P->>K: PaymentAuthorized
    I->>K: OutOfStock
    K->>P: OutOfStock → refund authorization
    K->>O: OutOfStock → mark CANCELLED
```

## Order state machine

```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT
    PENDING_PAYMENT --> PAID: PaymentAuthorized
    PENDING_PAYMENT --> CANCELLED: PaymentFailed / OutOfStock
    PAID --> AWAITING_SHIPMENT: StockReserved
    PAID --> CANCELLED: OutOfStock (refund)
    AWAITING_SHIPMENT --> SHIPPED: ShipmentDispatched
    SHIPPED --> [*]
    CANCELLED --> [*]
```

## Kafka topic naming

`<domain>.<EventType>` — one event type per topic for clean evolution.

| Topic | Producer | Consumers |
|---|---|---|
| `orders.OrderCreated` | order-service | payment-service, inventory-service |
| `payments.PaymentAuthorized` | payment-service | order-service, shipping-service, notification-service |
| `payments.PaymentFailed` | payment-service | order-service, inventory-service, notification-service |
| `inventory.StockReserved` | inventory-service | order-service, shipping-service |
| `inventory.OutOfStock` | inventory-service | order-service, payment-service, notification-service |
| `shipping.ShipmentDispatched` | shipping-service | order-service, notification-service |

Each topic gets a corresponding `.DLQ` topic for poison messages.

## Transactional Outbox

Every state-changing API call writes the domain row **and** an `outbox_event` row in the **same JPA transaction**. A separate component (Week 1: scheduled poller; Week 2: Debezium CDC) drains the outbox to Kafka. This eliminates the dual-write problem (DB committed but Kafka publish failed, or vice versa).

```mermaid
flowchart LR
    A[OrderService.placeOrder] --> B{JPA tx}
    B --> C[orders row]
    B --> D[outbox_event row]
    E[OutboxPublisher<br/>@Scheduled] --> F[Kafka]
    D -.poll.-> E
    E --> G[mark outbox row PUBLISHED]
```

## Idempotency

Every `POST /api/orders` accepts an `Idempotency-Key` header (UUID). The first request stores the response in Valkey/Redis with TTL = 24 h. Subsequent requests with the same key return the cached response without re-executing the saga.

Inbound Kafka consumers use a `processed_events` table with `(consumer_group, event_id)` as primary key to guard against at-least-once delivery duplicates.

## Failure handling

1. **Retry** — Spring Kafka `DefaultErrorHandler` with exponential backoff (1s → 2s → 4s → 8s, max 4 attempts).
2. **DLQ** — exhausted retries route to `<topic>.DLQ`.
3. **Replay** — `POST /admin/dlq/replay?topic=...&offset=...` re-publishes to the original topic after the operator triages the issue.
4. **Circuit breaker** — Resilience4j on outbound HTTP (mock payment gateway, mock shipping carrier).
