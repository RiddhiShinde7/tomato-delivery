# API guide

Interactive docs with every field are at `/docs` on a running app. This page explains the rules behind them.

- Send the token as `Authorization: Bearer <token>`. Tokens last 24 hours.
- JSON fields use `snake_case`, and times are UTC in ISO 8601 format.

## Endpoints

| Endpoint | Who | Notes |
|---|---|---|
| `POST /api/auth/register` | Anyone | Role is `CUSTOMER`, `RESTAURANT` (needs `location`) or `RIDER` (optional `rider_capacity`) |
| `POST /api/auth/login` | Anyone | Returns a token |
| `POST /api/orders` | Customer | Needs an `Idempotency-Key` header |
| `GET /api/orders` | Anyone signed in | Your 50 newest orders; admins see everyone's |
| `GET /api/orders/:id` | People on the order, admin | |
| `POST /api/orders/:id/status` | [Depends on the step](#change-the-status) | Body: `{"status": "READY"}` |
| `GET /api/orders/:id/track` | People on the order, admin | [Live updates](#track-an-order-live) |
| `GET /api/restaurants` | Anyone signed in | Restaurants that can take orders, and how busy they are |
| `POST /api/riders/:id/location` | That rider | Body: `{"lat": 12.97, "lng": 77.59}`. Also marks them online |
| `GET /api/riders/:id/offers` | That rider | Offers still open |
| `GET /api/riders/:id/offers/details` | That rider | The same offers with places, price and deadline |
| `POST /api/riders/:id/offers/:offerId/accept` | That rider | Safe to repeat |
| `POST /api/support/ask` | People on the order | Body: `{"question": "Why is it late?", "order_id": 12}`. Without `order_id`, uses the customer's latest order |
| `GET /api/ops/overview` | Admin | Online riders, orders by status, and areas short of riders |
| `GET /api/ops/delays` | Admin | Late orders and why |
| `POST /api/payments/webhook` | [Signed requests](#payment-webhook) | |
| `POST /api/eval/actors` | Anyone | Only exists when `EVAL_ENABLED=true` |
| `GET /api/demo` | Anyone | Demo accounts. Only exists when `DEMO_ENABLED=true` |
| `POST /api/demo/orders/:id/pay` | The customer | Pays with pretend money. Only exists when `DEMO_ENABLED=true` |

## Create an order

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: 5f0c6d1e" \
  -H "Content-Type: application/json" \
  -d '{
    "restaurant_id": 1,
    "items": [{"name": "Paneer roll", "quantity": 2, "price": 150.50}],
    "dropoff": {"lat": 12.98, "lng": 77.60}
  }'
```

| Request | Answer |
|---|---|
| New key | `201` with the new order |
| Same key, same body | `200` with the original order |
| Same key, different body | `409 IDEMPOTENCY_KEY_REUSED` |

Keys belong to one customer, so two customers can use the same key.

## Change the status

`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED`

| Change | Who |
|---|---|
| to `ACCEPTED` | Restaurant, and only once the order is paid |
| to `READY` | Restaurant |
| to `PICKED_UP`, `DELIVERED` | The assigned rider |
| to `CANCELLED` | Customer while `PLACED`; restaurant until `READY`; admin until `PICKED_UP` |

An admin can make any legal change. An impossible change returns `409`; a possible change by the wrong role returns
`403`.

## Track an order live

The response is a stream of Server-Sent Events. The first event arrives at once, and the stream ends when the order is
delivered or cancelled. Every event (`status`, `rider_assigned`, `location`) has the same fields:

```text
event:location
data:{"order_id":12,"status":"PICKED_UP","rider_id":7,"rider_location":{"lat":12.97,"lng":77.59},"eta_minutes":8,"eta_seconds":452,"sent_at":"..."}
```

Lines starting with `:` are keep-alives, sent every 15 seconds. The browser's `EventSource` cannot send a token, so use
`fetch`, as `frontend/src/lib/eventStream.js` does. After losing the connection, connect again: every event holds the
full state, so nothing is missed.

## Payment webhook

```text
X-Signature: t=<unix seconds>,v1=<hex HMAC-SHA256 of "<t>.<raw body>">
```

```json
{"id": "evt_1", "type": "payment.succeeded", "data": {"order_id": 12, "amount": 301.00}}
```

| Event | Answer |
|---|---|
| First time | `200 {"result": "PROCESSED"}` |
| Already processed | `200 {"result": "DUPLICATE"}`, and nothing changes |
| A type we do not use | `200 {"result": "IGNORED"}` |
| Missing, wrong or forged signature | `401 INVALID_SIGNATURE` |
| Signed more than 5 minutes ago | `401 SIGNATURE_EXPIRED` |
| Amount differs from the order total | `400 AMOUNT_MISMATCH` |
| The order was cancelled | `409 ORDER_CANCELLED` |

## Errors

Every error looks like this. Use `code` in programs; `message` is for people.

```json
{"error": {"code": "ILLEGAL_TRANSITION", "message": "An order cannot go from PLACED to DELIVERED", "details": []}}
```

| Status | Codes |
|---|---|
| `400` | `VALIDATION_FAILED` (see `details`), `INVALID_JSON`, `INVALID_PARAMETER`, `INVALID_IDEMPOTENCY_KEY`, `LOCATION_REQUIRED`, `AMOUNT_MISMATCH` |
| `401` | `UNAUTHORIZED`, `INVALID_CREDENTIALS`, `INVALID_SIGNATURE`, `SIGNATURE_EXPIRED` |
| `403` | `FORBIDDEN` |
| `404` | `NOT_FOUND` |
| `409` | `ILLEGAL_TRANSITION`, `PAYMENT_REQUIRED`, `RIDER_REQUIRED`, `OFFER_EXPIRED`, `OFFER_WITHDRAWN`, `ORDER_NOT_AVAILABLE`, `ORDER_CANCELLED`, `IDEMPOTENCY_KEY_REUSED`, `EMAIL_TAKEN` |
| `429` | `RATE_LIMITED` |
| `500` | `INTERNAL_ERROR` |

## Rate limits

| Requests | Limit per minute |
|---|---|
| Most requests | 1,200 per user |
| Support questions | 20 per user |
| Login and register | 120 per IP address |

Every limited response has `X-RateLimit-Limit` and `X-RateLimit-Remaining`. Over the limit, you get `429` with
`Retry-After` in seconds. The payment webhook and eval hook are not limited.
