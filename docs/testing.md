# Testing

| Suite | Tests | What it needs |
|---|---|---|
| Backend | 231 | Docker, for a real MySQL and Redis |
| Frontend | 63 | Node 22 |
| Simulator | Whole system under load | A running app |

## Run the backend tests

```bash
cd backend && ./gradlew test
```

The tests start their own databases, so nothing you have running is touched. Afterwards, open
`backend/build/reports/jacoco/test/html/index.html` for the coverage (98% of lines).

With Colima instead of Docker Desktop, set these first:

```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock" TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

## Run the frontend tests

```bash
cd frontend && npm install && npm test
```

## Run the simulator

It creates 200 orders and 100 moving riders, delivers everything, and fails if an order goes to two riders, a rider is
overloaded or an order is not delivered.

```bash
docker compose run --rm simulator
```

To test a deployment instead (needs Node 18 or later, and `EVAL_ENABLED=true` on the deployment):

```bash
node simulator/simulate.mjs https://your-app.example.com
```

`ORDERS`, `RIDERS` and `SECONDS` change its size. For example, the brief's 300 orders within 2 minutes:

```bash
docker compose run --rm -e ORDERS=300 -e SECONDS=100 simulator
```

## What the tests focus on

| Area | Tests |
|---|---|
| **Races:** accepting at the last moment, parallel workers, cancelling while accepting, repeated webhooks and orders | `DispatchTest`, `DispatchQueueTest`, `OrderRaceTest`, `PaymentWebhookTest`, `OrderApiTest` |
| **Choosing riders:** nearest, batching, surge | `DispatchTest`, `BatchingTest`, `SurgeDispatchTest`, `SurgeLevelTest` |
| **Order rules:** every step for every role | `OrderStatusTest`, `OrderTest`, `OrderAccessTest` |
| **Security:** forged signatures and tokens, other people's orders | `WebhookSignatureTest`, `AuthApiTest`, `ErrorFormatTest` |
| **AI:** invented answers, trick questions, outages | `AiSupportTest`, `SupportToolsTest` |
| **Website:** what each person sees and can press | `*.test.jsx`, next to each page |

## Writing a test

- For API tests, extend `ApiTest`. It has helpers such as `newUser`, `newRestaurant` and `postJsonAs`.
- For dispatch, extend `DispatchTestBase`. Background workers are off in tests, so call `worker.processDueJobs()` when
  you want one to run, and `surge.refresh()` to measure demand.
- For races, `Race.run` starts tasks at the same moment. Use `@RepeatedTest`, because a race may not show every time.
- Tests share one database, so create your own actors instead of relying on what is there.
- For pages, use `fakeBackend` and `renderSignedIn` from `frontend/src/test`.
- Name a test after the behaviour it protects, such as `aFullRiderIsNeverGivenAnotherOrder`.
- Tests never call a real AI service.
