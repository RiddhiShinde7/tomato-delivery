-- Who cancelled an order and when, so the customer can be told.
ALTER TABLE orders
    ADD COLUMN cancelled_at DATETIME(6) NULL,
    ADD COLUMN cancelled_by VARCHAR(20) NULL;

-- Nothing changes after a cancellation, so the last update is when it happened.
UPDATE orders SET cancelled_at = updated_at WHERE status = 'CANCELLED';
