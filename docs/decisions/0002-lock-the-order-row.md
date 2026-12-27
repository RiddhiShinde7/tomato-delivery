# 2. Lock the order row for every change

**Problem.** A rider can accept in the same millisecond as the offer expires or the customer cancels.

**Decision.** Accepting, expiring, cancelling, paying and every status change lock the order row first
(`SELECT ... FOR UPDATE`), then check what is still allowed. A unique column on `offers` backs this up in the database.

**Why not optimistic locking (a version number)?** It would also be correct, but the loser gets a failure to retry. Here,
the loser simply waits a moment and gets a clear answer, such as "the time to accept has passed".

**Why not a lock in Redis?** It can expire while the work is still running. The database lock ends exactly when the
transaction does.

**What we give up.** Changes to one order wait for each other. Different orders never do, so this does not limit growth.
