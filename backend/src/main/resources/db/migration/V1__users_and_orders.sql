CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NULL,      -- null for eval actors, who only use tokens
    password_hash VARCHAR(100) NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

-- Restaurants and riders share their id with the user who logs in.
CREATE TABLE restaurants (
    id  BIGINT NOT NULL PRIMARY KEY,
    lat DOUBLE NOT NULL,
    lng DOUBLE NOT NULL,
    CONSTRAINT fk_restaurants_user FOREIGN KEY (id) REFERENCES users (id)
);

CREATE TABLE riders (
    id       BIGINT NOT NULL PRIMARY KEY,
    capacity INT    NOT NULL,
    CONSTRAINT fk_riders_user FOREIGN KEY (id) REFERENCES users (id)
);

CREATE TABLE orders (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT         NOT NULL,
    restaurant_id   BIGINT         NOT NULL,
    rider_id        BIGINT         NULL,
    status          VARCHAR(20)    NOT NULL,
    payment_status  VARCHAR(20)    NOT NULL,
    total           DECIMAL(10, 2) NOT NULL,
    dropoff_lat     DOUBLE         NOT NULL,
    dropoff_lng     DOUBLE         NOT NULL,
    idempotency_key VARCHAR(255)   NOT NULL,
    request_hash    CHAR(64)       NOT NULL,
    created_at      DATETIME(6)    NOT NULL,
    updated_at      DATETIME(6)    NOT NULL,
    -- This constraint is what guarantees no duplicate orders, even for simultaneous requests.
    CONSTRAINT uk_orders_idempotency UNIQUE (customer_id, idempotency_key),
    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES users (id),
    CONSTRAINT fk_orders_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurants (id),
    CONSTRAINT fk_orders_rider FOREIGN KEY (rider_id) REFERENCES riders (id)
);

CREATE TABLE order_items (
    order_id BIGINT         NOT NULL,
    position INT            NOT NULL,
    name     VARCHAR(100)   NOT NULL,
    quantity INT            NOT NULL,
    price    DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (order_id, position),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id)
);
