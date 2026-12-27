# 6. Prefer batching without waiting for it

**Problem.** One rider can often take two orders in nearly the same trip, which matters most when riders are short.

**Decision.** When choosing a rider, prefer one who is already going to the same restaurant for a nearby customer. When
an area is short of riders, search further and batch over longer distances, and add the expected wait to ETAs.

**Why not hold orders back to build batches?** Food would get cold for a match that may never come, and the brief asks
for a rider within seconds.

**Why not raise prices in a surge?** The brief has no surge pricing, and the total must match what the customer agreed to.

**What we give up.** Orders ready a few minutes apart are not batched, although waiting would have found the match. The
rider chosen may not be the nearest. ETAs assume a direct trip, so the second customer's can be a few minutes short.
