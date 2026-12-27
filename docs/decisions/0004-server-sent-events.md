# 4. Stream tracking with Server-Sent Events

**Problem.** Customers should see their rider move without reloading.

**Decision.** Keep one HTTP response open per viewer and send events down it. Every event holds the full state, not just
what changed.

**Why not WebSockets?** They allow talking in both directions, which tracking does not need, and use their own protocol,
which proxies and login code must support separately. SSE is ordinary HTTP.

**Why not ask every few seconds?** Updates would arrive late, and most requests would find nothing new.

**What we give up.** Viewers are kept in the app's memory, so running several copies would need Redis pub/sub. The
browser's own `EventSource` cannot send a token, so the website reads the stream with `fetch`.
