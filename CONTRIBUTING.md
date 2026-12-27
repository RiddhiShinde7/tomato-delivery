# Contributing

## Set up

You need Docker, JDK 17 and Node 22.

1. Start only the databases:

   ```bash
   docker compose up -d mysql redis
   ```

2. Start the backend, or run `TomatoApplication` from your IDE with the `local` profile:

   ```bash
   cd backend && ./gradlew bootRun --args='--spring.profiles.active=local'
   ```

3. Start the website, which opens on http://localhost:5173 and reloads as you edit:

   ```bash
   cd frontend && npm install && npm run dev
   ```

If port 8080 is taken, the full app is probably running. Stop it with `docker compose stop app`.

## Find your way around

Start with [Architecture](docs/architecture.md). To follow one order through the code, read `OrderController`, then
`OrderService`, `DispatchService`, `OfferService` and `TrackingGateway`.

## Conventions

- **Packages are features**, not layers. Everything about dispatch is in `dispatch`.
- **Controllers** only handle HTTP. Rules belong in services, or in the entity if they protect its own state.
- **Status changes** go through `Order.moveTo` or `Order.cancel`, with the row locked by `findByIdForUpdate`.
- **Lock the order before its offers**, always in that order, so two transactions cannot block each other.
- **Errors:** throw `ApiException` with a code. Add the code to the [API guide](docs/api.md#errors).
- **Database changes** are new files in `db/migration`. Never edit one that has been released.
- **Comments** say why, not what.
- **Frontend colours** come from the variables in `styles/themes.css`, so every portal keeps its look.

## Before you share a change

- Run the [backend and frontend tests](docs/testing.md).
- If you touched dispatch, also run the simulator.
- Update the docs in the same change.
- Check that no secrets are included. They belong in `.env`.
