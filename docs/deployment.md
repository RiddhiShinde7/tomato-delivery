# Deployment

The app runs anywhere Docker does. The `Dockerfile` builds the website and the backend into one image.

> The Docker setup is tested locally. The steps for a public server below have not been run yet.

## Settings

All settings are environment variables. `docker-compose.yml` has defaults that are only safe on your own machine.

| Variable | Needed | What it does |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Yes | MySQL connection. Docker Compose sets the first two |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | | Redis connection. Defaults to `localhost`, `6379` and no password |
| `JWT_SECRET` | Yes | Signs login tokens. At least 32 characters, or the app will not start |
| `WEBHOOK_SECRET` | Yes | Checks payment webhooks. The brief asks for `whsec_aiopen_r2_test` |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | | Creates an admin at startup |
| `AI_API_KEY`, `AI_BASE_URL`, `AI_MODEL` | | [AI support](#ai-support) |
| `EVAL_ENABLED` | | Turns on `POST /api/eval/actors`. The evaluation needs this |
| `DEMO_ENABLED` | | Adds demo accounts, including an admin, and the Pay button |

Dispatch, surge and rate limit settings are in `backend/src/main/resources/application.yml`.

## Go live on one server

Use a Linux server with Docker and at least 2 GB of memory.

1. Copy the project to the server.
2. Create `.env` from `.env.example`, with private values for `JWT_SECRET`, `DB_PASSWORD` and `DB_ROOT_PASSWORD`. To
   generate a secret:

   ```bash
   openssl rand -hex 32
   ```

3. Start it:

   ```bash
   docker compose up -d --build
   ```

4. Put a reverse proxy with HTTPS in front of port 8080, and block that port from outside. The proxy must not buffer
   `/api/orders/*/track`, or live tracking will arrive late. With Caddy, this is the whole configuration:

   ```text
   your-app.example.com {
       reverse_proxy localhost:8080 {
           flush_interval -1
       }
   }
   ```

5. Check it, then run the [simulator](testing.md#run-the-simulator) against it:

   ```bash
   curl https://your-app.example.com/actuator/health
   ```

Choose database passwords before the first start. MySQL only reads them when it creates its data, so changing them later
in `.env` alone locks the app out.

For real customers, also set `EVAL_ENABLED=false` and `DEMO_ENABLED=false`. Both hand out access to anyone.

## Update and roll back

Update by copying the new version and running `docker compose up -d --build` again. The app is down for a few seconds
while it restarts. Database changes run by themselves at startup.

To roll back, do the same with the previous version. All database changes so far only add columns and indexes, so older
code keeps working. Back up first anyway.

## Backups

Only MySQL needs a backup.

```bash
docker compose exec -T mysql sh -c 'exec mysqldump --single-transaction --no-tablespaces -utomato -p"$MYSQL_PASSWORD" tomato' > backup.sql
```

To restore into an empty database:

```bash
docker compose exec -T mysql sh -c 'exec mysql -utomato -p"$MYSQL_PASSWORD" tomato' < backup.sql
```

`docker compose down` keeps the data. `docker compose down -v` deletes it.

## AI support

Set `AI_API_KEY` in `.env` and start the app again. The default is Google Gemini, whose key is free to create at
https://aistudio.google.com/apikey.

The app uses the OpenAI chat completions format, so other services work too. For Groq, for example, set
`AI_BASE_URL=https://api.groq.com/openai/v1` and `AI_MODEL=openai/gpt-oss-120b`.

Without a key, or when a free limit runs out, support still answers from real order data, using templates.
