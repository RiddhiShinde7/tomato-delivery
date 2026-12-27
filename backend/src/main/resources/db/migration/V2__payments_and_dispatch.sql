-- Every webhook event we have processed, so a repeated event has no effect.
CREATE TABLE payment_events (
    id         VARCHAR(255)   NOT NULL PRIMARY KEY,
    order_id   BIGINT         NOT NULL,
    amount     DECIMAL(10, 2) NOT NULL,
    created_at DATETIME(6)    NOT NULL,
    CONSTRAINT fk_payment_events_order FOREIGN KEY (order_id) REFERENCES orders (id)
);

-- Slots in use: orders the rider is carrying plus offers waiting for their answer.
ALTER TABLE riders
    ADD COLUMN active_orders INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_riders_capacity CHECK (active_orders BETWEEN 0 AND capacity);

CREATE TABLE offers (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id      BIGINT      NOT NULL,
    rider_id      BIGINT      NOT NULL,
    status        VARCHAR(20) NOT NULL,
    expires_at    DATETIME(6) NOT NULL,
    created_at    DATETIME(6) NOT NULL,
    -- Holds the order id while the offer is live, otherwise null. Being unique, it makes the
    -- database itself refuse a second live offer for the same order.
    live_order_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN status IN ('PENDING', 'ACCEPTED') THEN order_id END) STORED,
    CONSTRAINT uk_offers_live_order UNIQUE (live_order_id),
    CONSTRAINT fk_offers_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_offers_rider FOREIGN KEY (rider_id) REFERENCES riders (id),
    INDEX idx_offers_rider (rider_id, status)
);

-- The dispatch queue: "look at this order at this time". One row per order that needs a rider.
CREATE TABLE dispatch_jobs (
    order_id BIGINT      NOT NULL PRIMARY KEY,
    run_at   DATETIME(6) NOT NULL,
    INDEX idx_dispatch_jobs_run_at (run_at),
    CONSTRAINT fk_dispatch_jobs_order FOREIGN KEY (order_id) REFERENCES orders (id)
);
