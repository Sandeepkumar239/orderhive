CREATE TABLE orders (
    id              UUID         PRIMARY KEY,
    customer_id     VARCHAR(64)  NOT NULL,
    status          VARCHAR(32)  NOT NULL,
    currency        VARCHAR(3)   NOT NULL,
    total_cents     BIGINT       NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version         BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_orders_customer       ON orders (customer_id);
CREATE INDEX idx_orders_status         ON orders (status);
CREATE INDEX idx_orders_created_at     ON orders (created_at);

CREATE TABLE order_items (
    id              BIGSERIAL    PRIMARY KEY,
    order_id        UUID         NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    sku             VARCHAR(64)  NOT NULL,
    quantity        INT          NOT NULL CHECK (quantity > 0),
    unit_price_cents BIGINT      NOT NULL CHECK (unit_price_cents >= 0)
);
CREATE INDEX idx_order_items_order_id  ON order_items (order_id);

CREATE TABLE outbox_event (
    id              UUID         PRIMARY KEY,
    aggregate_type  VARCHAR(64)  NOT NULL,
    aggregate_id    VARCHAR(64)  NOT NULL,
    event_type      VARCHAR(64)  NOT NULL,
    topic           VARCHAR(128) NOT NULL,
    payload         JSONB        NOT NULL,
    headers         JSONB        NOT NULL DEFAULT '{}'::jsonb,
    occurred_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at    TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unpublished
    ON outbox_event (occurred_at)
    WHERE published_at IS NULL;

CREATE TABLE idempotency_key (
    key             VARCHAR(64)  PRIMARY KEY,
    response_status INT          NOT NULL,
    response_body   JSONB        NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at      TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_idempotency_expires_at ON idempotency_key (expires_at);

CREATE TABLE processed_event (
    consumer_group  VARCHAR(64)  NOT NULL,
    event_id        UUID         NOT NULL,
    processed_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer_group, event_id)
);
