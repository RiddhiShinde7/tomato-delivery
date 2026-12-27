# 3. Keep rider positions only in Redis

**Problem.** Thousands of riders send a position every 5 seconds, and dispatch needs the nearest ones quickly.

**Decision.** Keep only the latest position, in a Redis GEO set, with the time of the last ping in a second set. Pings
never touch MySQL.

**Why not MySQL?** It would mean about 1,000 disk writes a second for data that is worthless after a minute.

**What we give up.** There is no history of where riders went. If Redis restarts, riders disappear until their next
ping, a few seconds later.
