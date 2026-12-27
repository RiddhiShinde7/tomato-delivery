# Tomato Delivery

A food delivery service: orders, rider dispatch, live tracking, payments and AI support, with a website for
customers, restaurants, riders and operations.

**Built with** Java 17, Spring Boot 4, MySQL 8.4, Redis 7, React 19 and Docker.

- **Orders** are safe to retry, and can only move through legal steps.
- **Dispatch** offers each order to the nearest free rider, never to two at once, and never beyond a rider's capacity.
- **Tracking** streams the rider's position and a fresh ETA to the customer.
- **Payments** arrive through a signed webhook that is safe against forgery, replay and repeats.
- **AI support** answers from real order data, and falls back to templates.
- **Bonus features:** order batching, surge handling and rate limiting.

## Run it

You only need Docker.

```bash
docker compose up --build
```

- Website: http://localhost:8080
- API docs: http://localhost:8080/docs
- Health check: http://localhost:8080/actuator/health

New to Docker? [Running locally](docs/running-locally.md) has the steps for Windows, macOS and Linux.

The defaults work for local use. For AI answers, copy `.env.example` to `.env` and set `AI_API_KEY`
([details](docs/deployment.md#ai-support)).

## Try a delivery

Open http://localhost:8080 in three browser tabs and use "Quick sign-in" to be a different person in each. Every tab
keeps its own session.

1. **Customer:** order from a restaurant and pay. The order page then says what is happening and who acts next.
2. **Restaurant:** sign in as the one you ordered from, accept the order and mark the food ready.
3. **Rider:** switch to online and accept the offer within 30 seconds. The rider then moves to each stop automatically.
4. Back in the customer's tab, watch the rider move on the map.

## Test it

```bash
cd backend && ./gradlew test
```

```bash
cd frontend && npm install && npm test
```

The simulator plays a busy evening against the running app, and fails if an order goes to two riders or a rider is
overloaded:

```bash
docker compose run --rm simulator
```

See [Testing](docs/testing.md) for what is covered and how to test a deployment.

## Three questions about dispatch

**How is double assignment prevented?** Accepting, expiring and cancelling all lock the order row first, so they
happen one at a time. As a second safeguard, a unique column on `offers` makes the database refuse two live offers for
one order.

**What if a rider accepts after the timeout?** They get `409 OFFER_EXPIRED`, even if no worker has processed the
expiry yet, because accepting checks the deadline itself.

**How do location writes scale?** A ping overwrites two small Redis entries and never touches MySQL. Riders silent for
60 seconds are ignored by the search straight away, and removed by a cleanup every 10 seconds.

## Documentation

| Read this | For |
|---|---|
| [Running locally](docs/running-locally.md) | Setup on Windows, macOS and Linux, and common problems |
| [Architecture](docs/architecture.md) | How the parts fit together, with diagrams, and how dispatch works |
| [API guide](docs/api.md) | Endpoints, roles, errors, idempotency, live tracking and webhooks |
| [Data model](docs/data-model.md) | Tables, constraints and indexes |
| [Testing](docs/testing.md) | Running and writing tests, and the load test |
| [Deployment](docs/deployment.md) | Settings, going live, backups and AI support |
| [Operations](docs/operations.md) | What to check when something goes wrong, and how to scale |
| [Security](docs/security.md) | What protects what, and known limits |
| [Decisions](docs/decisions/README.md) | Why it was built this way, and what was given up |
| [Contributing](CONTRIBUTING.md) | Local setup, code layout and conventions |

## Assumptions

The brief leaves these open:

- It does not define the request body for creating an order, so the [one we use](docs/api.md#create-an-order) is our
  choice.
- There is no menu API in the brief, so the customer's request includes item prices. A real service would look prices
  up. For the same reason, the menus on the website are part of the frontend (`frontend/src/lib/menus.js`).
- A successful payment allows the restaurant to accept an order; it does not accept it automatically.
- The brief has no refunds. When a paid order is cancelled, the website promises one within 5 to 7 business days, but
  the mock payment provider does not send any money back.
- The payment amount must equal the order total, in the same unit.
- Riders made by the eval hook start online at a random point near `near`, and go offline after 60 seconds without a
  ping.
- Surge changes how we look for riders and what we promise, never the price, because the brief has no surge pricing.
- Admins cannot register. Set `ADMIN_EMAIL` and `ADMIN_PASSWORD` to create one at startup.
