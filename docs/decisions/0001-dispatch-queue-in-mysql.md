# 1. Keep the dispatch queue in MySQL

**Problem.** An order that becomes ready must be dispatched in the background, even if the app crashes at that moment.

**Decision.** Store jobs in a `dispatch_jobs` table, saved in the same transaction as the status. Workers take jobs with
`FOR UPDATE SKIP LOCKED`.

**Why not a message queue such as Kafka or RabbitMQ?** The order and the message would be saved in two systems. A crash
between them would leave an order that is ready but never dispatched, unless we added an outbox table, which is this
table anyway. It would also be one more system to run.

**What we give up.** Workers check the table five times a second, so an order can wait up to 0.2 seconds. A dedicated
queue would handle far more than the few orders a second this service needs.
