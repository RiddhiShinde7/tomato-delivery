# Architecture

One Spring Boot app serves the API and the website. MySQL holds everything that must never be lost. Redis holds rider
positions and request counters, which can be.

```mermaid
flowchart LR
    Website[Website<br>customer, kitchen, rider, operations] -->|JSON and live stream| App
    Provider[Payment provider] -->|signed webhook| App
    App[Spring Boot app<br>API and dispatch workers] -->|orders, offers, queue| MySQL[(MySQL)]
    App -->|positions, rate limits| Redis[(Redis)]
    App -->|support questions| AI[AI service<br>Gemini by default]
```

## Backend packages

One package per feature, in `backend/src/main/java/com/tomato`:

| Package | What it does |
|---|---|
| `auth` | Register, login, JWT tokens, roles |
| `order` | Order API, state machine, idempotency, access rules |
| `payment` | Signed payment webhook, and a mock payment provider that calls it |
| `location` | Rider positions in Redis, nearest-rider search, offline detection |
| `dispatch` | Queue, workers, offers, batching and accepting |
| `surge` | Spots areas that are short of riders |
| `tracking` | Live updates (SSE) and ETA |
| `delay` | Works out why an order is late |
| `support` | AI support and its template fallback |
| `ratelimit` | Requests-per-minute limits |
| `restaurant`, `rider` | Restaurant and rider records |
| `ops` | Figures and rider positions for the operations page |
| `demo` | Demo accounts and the Pay button's endpoint |
| `eval` | Test hook that creates actors |
| `common` | Error format and shared types |
| `config` | Security, settings, API docs |

Features tell each other what happened through Spring events (`OrderStatusChanged`, `RiderAssigned`, `RiderMoved`), so
the order code does not need to know about dispatch or tracking.

## Life of an order

```mermaid
stateDiagram-v2
    [*] --> PLACED
    PLACED --> ACCEPTED: restaurant, once paid
    ACCEPTED --> READY: restaurant
    READY --> PICKED_UP: assigned rider
    PICKED_UP --> DELIVERED: assigned rider
    PLACED --> CANCELLED: customer, restaurant or admin
    ACCEPTED --> CANCELLED: restaurant or admin
    READY --> CANCELLED: admin
    DELIVERED --> [*]
    CANCELLED --> [*]
```

`Order.moveTo` is the only code that changes the status, and it refuses illegal steps. The order row is locked while it
changes, so two people cannot change the same order at once.

## Dispatch

```mermaid
sequenceDiagram
    participant K as Restaurant
    participant A as App
    participant Q as Queue (MySQL)
    participant W as Dispatch worker
    participant R as Rider
    K->>A: Food is ready
    A->>Q: Save status and job together
    W->>Q: Take the next due job
    W->>W: Pick the best free rider and take a slot
    W->>R: Offer, valid for 30 seconds
    alt accepted in time
        R->>A: Accept
        A->>A: Lock order, check deadline, assign
    else no answer
        W->>Q: Expire the offer and try the next rider
    end
```

1. When an order becomes `READY`, a job is saved to the `dispatch_jobs` table in the same transaction. An order can
   therefore never be ready without being queued.
2. Four background workers take due jobs. `FOR UPDATE SKIP LOCKED` gives each worker a different job. If a worker dies,
   its job becomes visible again after 5 seconds.
3. The worker chooses a rider, takes one of their slots and saves an offer.
4. If the rider does not accept within 30 seconds, the offer expires and the next rider is asked.
5. If nobody is free, the order stays queued and is tried again every 2 seconds.

### Choosing a rider

Riders must be online, have a free slot and be within 5 km of the restaurant. They are then sorted by:

1. **Asked least often** about this order, so one rider who ignores offers cannot hold it up.
2. **Able to batch it:** already on the way to the same restaurant, for a customer within 1.5 km of this one.
3. **Nearest** to the restaurant.

### Batching

Batching only happens while the rider is still on the way to the restaurant, so nobody is sent back. A rider's capacity
always applies. Batching decides who is asked first; it never makes an order wait for a second one.

### Surge

Every 5 seconds, the app compares orders waiting for a rider with free riders around each restaurant that has waiting
orders. Nearby restaurants count together, because they share the same riders.

| Level | When | Search and batching distance | Added to ETAs |
|---|---|---|---|
| Normal | Fewer than 3 orders waiting, or enough free riders | 5 km and 1.5 km | Nothing |
| Busy | More orders waiting than free riders | 1.5 times as far | 5 minutes |
| Surge | More than twice as many orders waiting as free riders | Twice as far | 10 minutes |

Customers see the extra time before they order, and operations sees which restaurants are short. Prices never change.

### What keeps it correct

| Risk | Protection | Backed up by |
|---|---|---|
| Order goes to two riders | Every change locks the order row first | Unique column `offers.live_order_id` |
| Rider gets too many orders | `UPDATE ... WHERE active_orders < capacity` checks and takes a slot in one step | `CHECK` constraint on `riders` |
| Rider accepts too late | Accepting checks the deadline itself | A worker also expires the offer |
| Order cancelled while a rider decides | Cancelling withdraws the offer under the same lock | |
| Worker crashes | Jobs live in MySQL and reappear after 5 seconds | |

## Live tracking and ETA

Each ping or status change sends the order's full current state to everyone watching it. Updates are sent from
background threads after the change is committed, so a slow viewer never delays a rider and nobody sees a change that
is then rolled back.

The ETA adds up the steps still to come: cooking, finding a rider, handover and travel. Travel time is the
straight-line distance plus 30% for roads, at 25 km/h. For a rider carrying two orders, each ETA assumes a direct trip,
so the second customer's can be a few minutes short.

## AI support

The AI gets two tools, `get_order_status` and `get_delay_reason`, which read real order data. To stop invented answers:

- An answer is only used if the AI actually looked up an order first. Otherwise a template answers.
- The tools check access again, so a trick question cannot reveal someone else's order.
- Refund amounts and times come from the order. The AI is told never to promise a refund for an order that is not
  cancelled.
- `status` and `delay_reason` in the response come from the database, never from the AI.

Delay reasons are plain rules: each step is compared with its usual time, and the step that ran over the most is the
reason. Customers and operations therefore always see the same reason.

## Frontend

A React app built with Vite, in `frontend/src`. The Docker build puts it inside the Spring Boot app, so there is one
thing to deploy and one address.

| Folder | What it holds |
|---|---|
| `pages` | One folder per portal: `customer`, `restaurant`, `rider`, `admin` |
| `components` | Pieces shared by several pages, such as the map |
| `session` | Who is signed in |
| `lib` | API calls, reading the live stream, small helpers |
| `styles` | `themes.css` holds each portal's colours; then shared pieces, and one file per portal |
| `test` | Helpers for the tests, such as a fake backend |

The customer's order page uses the live stream. Other pages ask again every 2 to 30 seconds.
