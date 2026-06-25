CREATE TABLE shipment (
    id              UUID         PRIMARY KEY,
    order_id        UUID         NOT NULL UNIQUE,
    tracking_number VARCHAR(64),
    carrier         VARCHAR(32),
    status          VARCHAR(32)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE saga_state (
    order_id         UUID        PRIMARY KEY,
    payment_done     BOOLEAN     NOT NULL DEFAULT false,
    stock_reserved   BOOLEAN     NOT NULL DEFAULT false,
    shipment_created BOOLEAN     NOT NULL DEFAULT false,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE processed_event (
    consumer_group VARCHAR(64) NOT NULL,
    event_id       UUID        NOT NULL,
    processed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer_group, event_id)
);
