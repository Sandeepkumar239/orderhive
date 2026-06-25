CREATE TABLE payment (
    id              UUID         PRIMARY KEY,
    order_id        UUID         NOT NULL UNIQUE,
    amount_cents    BIGINT       NOT NULL,
    currency        VARCHAR(3)   NOT NULL,
    status          VARCHAR(32)  NOT NULL,
    authorization_code VARCHAR(64),
    failure_reason  VARCHAR(255),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_payment_order_id ON payment (order_id);

CREATE TABLE processed_event (
    consumer_group  VARCHAR(64)  NOT NULL,
    event_id        UUID         NOT NULL,
    processed_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer_group, event_id)
);
