# Operations

## Is it healthy?

| Check | Healthy |
|---|---|
| `GET /actuator/health` | `{"status":"UP"}`. Covers MySQL and Redis |
| `docker compose ps` | All services running, `mysql` and `redis` healthy |
| Operations page, "Short of riders" | Empty |
| Operations page, "Why orders are late" | No reason growing quickly |

```bash
docker compose logs -f app
```

## When something goes wrong

### Orders are not getting riders

1. On the operations page, look at "Short of riders" and "Riders online". If riders are online and full, there are
   simply too few of them.
2. If no riders are online, their pings are not arriving. A rider counts as offline after 60 seconds of silence.
3. If there are free riders, look for `Could not dispatch order` in the logs. That order is retried every 5 seconds.
4. Check whether the queue is moving. `overdue` should be close to zero:

   ```bash
   docker compose exec mysql sh -c 'mysql -utomato -p"$MYSQL_PASSWORD" tomato -e "SELECT COUNT(*) AS jobs, SUM(run_at < UTC_TIMESTAMP(6) - INTERVAL 10 SECOND) AS overdue FROM dispatch_jobs"'
   ```

### Payments are not arriving

| The provider gets | Cause |
|---|---|
| `401 INVALID_SIGNATURE` | `WEBHOOK_SECRET` differs from the provider's, or a proxy changed the body |
| `401 SIGNATURE_EXPIRED` | The server's clock is wrong, or the event took over 5 minutes to arrive |
| `400 AMOUNT_MISMATCH` | The amount is in another unit, such as paise |

### Support answers sound the same every time

They are templates. Look for `AI support failed` in the logs: `401` means a wrong key, `429` a used-up limit, and `503`
that the AI service is overloaded. Customers still get correct answers, so this is not urgent.

### Live tracking is delayed

A proxy is probably buffering the stream. See [Deployment](deployment.md#go-live-on-one-server).

### Redis is down

Riders cannot send positions and no new offers are made, while existing deliveries can still be completed. Rate limiting
switches itself off rather than refusing everyone. Nothing needs repair afterwards: jobs wait in MySQL, and riders
reappear with their next ping.

### The app was restarted

Nothing is lost. Jobs and offers are in MySQL, and the website reconnects to live tracking by itself.

## Growing

The target of 50,000 orders a day is less than one a second on average. Location pings are the real load: 5,000 riders
pinging every 5 seconds make 1,000 requests a second.

| Part | Running several copies of the app |
|---|---|
| Dispatch workers | Works. `SKIP LOCKED` shares out the jobs |
| Rate limits, rider positions | Work. They are in Redis |
| Surge | Works. Each copy measures it for itself |
| Live tracking | **Needs work.** Viewers are held in memory, so a ping handled by one copy would not reach viewers on another. Redis pub/sub between copies would fix it |

After that, the next limits would be splitting rider positions by city, and archiving old orders out of the main tables.
