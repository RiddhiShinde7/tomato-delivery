# Data model

Flyway creates the tables from `backend/src/main/resources/db/migration` at startup. Hibernate only checks that they
match the code. Never edit a migration that has been released; add a new one.

```mermaid
erDiagram
    users ||--o| restaurants : "runs"
    users ||--o| riders : "is"
    users ||--o{ orders : "places"
    restaurants ||--o{ orders : "cooks"
    riders |o--o{ orders : "delivers"
    orders ||--|{ order_items : "contains"
    orders ||--o{ offers : "is offered as"
    riders ||--o{ offers : "receives"
    orders ||--o| dispatch_jobs : "waits in"
    orders ||--o{ payment_events : "is paid by"
```

| Table | One row is | Worth knowing |
|---|---|---|
| `users` | A person who can sign in | Actors from the eval hook have no email or password |
| `restaurants`, `riders` | The extra details of a user | They share the user's `id` |
| `orders` | An order | Has a time column for each step, used for ETAs and delay reasons |
| `order_items` | A line of an order | Keeps the name and price as they were when ordered |
| `offers` | An order offered to a rider | Kept afterwards, so we know who was already asked |
| `dispatch_jobs` | An order that needs a rider | `run_at` says when to look at it next |
| `payment_events` | A webhook event we processed | The event's own ID is the key, so it cannot be processed twice |

## Rules the database enforces

These hold even if the Java code has a bug:

| Rule | How |
|---|---|
| A retried request never creates a second order | `UNIQUE (customer_id, idempotency_key)` |
| An order never has two live offers | `UNIQUE (live_order_id)`: a generated column that holds the order ID only while an offer is pending or accepted. `NULL`s do not clash, so past offers are allowed |
| A rider never exceeds their capacity | `CHECK (active_orders BETWEEN 0 AND capacity)` |
| A payment event counts once | Primary key on the event ID |
| One account per email | `UNIQUE (email)` |

## Indexes

| Index | Used by |
|---|---|
| `orders (status)` | Late orders, and orders waiting for a rider |
| `orders (restaurant_id, status)` | Finding orders to batch |
| `offers (rider_id, status)` | A rider's open offers |
| `dispatch_jobs (run_at)` | Taking the next due job |

## Redis

| Key | Type | Holds |
|---|---|---|
| `riders:positions` | GEO set | Each rider's latest position |
| `riders:last-seen` | Sorted set | When each rider last pinged |
| `rate:<rule>:<caller>:<minute>` | Counter | Requests this minute; deletes itself after 60 seconds |

Losing Redis loses nothing permanent. Riders reappear with their next ping.
