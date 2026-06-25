CREATE TABLE stock (
    sku            VARCHAR(64) PRIMARY KEY,
    available_qty  INT         NOT NULL CHECK (available_qty >= 0),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Seed a few SKUs for the smoke test
INSERT INTO stock (sku, available_qty) VALUES
    ('BOOK-42', 1000),
    ('MUG-7',    500),
    ('SHIRT-M',  250);

CREATE TABLE reservation (
    id          UUID         PRIMARY KEY,
    order_id    UUID         NOT NULL UNIQUE,
    status      VARCHAR(32)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE reservation_line (
    id              BIGSERIAL    PRIMARY KEY,
    reservation_id  UUID         NOT NULL REFERENCES reservation(id) ON DELETE CASCADE,
    sku             VARCHAR(64)  NOT NULL,
    quantity        INT          NOT NULL
);

CREATE TABLE processed_event (
    consumer_group VARCHAR(64) NOT NULL,
    event_id       UUID        NOT NULL,
    processed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer_group, event_id)
);
