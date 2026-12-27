-- When each step happened. Used for ETAs and to work out why an order is late.
ALTER TABLE orders
    ADD COLUMN paid_at      DATETIME(6) NULL,
    ADD COLUMN accepted_at  DATETIME(6) NULL,
    ADD COLUMN ready_at     DATETIME(6) NULL,
    ADD COLUMN assigned_at  DATETIME(6) NULL,
    ADD COLUMN picked_up_at DATETIME(6) NULL,
    ADD COLUMN delivered_at DATETIME(6) NULL,
    ADD INDEX idx_orders_status (status);
