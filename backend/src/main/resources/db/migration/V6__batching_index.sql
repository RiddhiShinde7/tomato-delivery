-- Batching looks up the orders a restaurant has waiting for pickup.
ALTER TABLE orders ADD INDEX idx_orders_restaurant_status (restaurant_id, status);
