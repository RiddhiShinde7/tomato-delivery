# Security

| Threat | Protection |
|---|---|
| Stolen password database | Passwords are hashed with BCrypt |
| Password guessing | 120 login attempts a minute per IP address |
| Finding out who has an account | A wrong password and an unknown email give the same answer |
| Forged login tokens | Tokens are signed (HMAC-SHA256) and expire after 24 hours |
| Reading or changing other people's orders | `OrderAccess` checks every request against the order's customer, restaurant and rider |
| Becoming an admin | Admins cannot register; one is created from the server's settings |
| Fake payments | The webhook checks a signature over the raw body, in constant time |
| Replayed payments | Events older than 5 minutes are refused, and each event ID counts once |
| Paying less than the total | The amount must match the order |
| SQL injection | Every query uses parameters |
| Tricking the AI into revealing orders | Its tools check the signed-in user's access, whatever the question says |
| Errors revealing internals | Unexpected errors answer "Something went wrong"; details go to the log |
| Weak configuration | The app refuses to start without a long `JWT_SECRET` and a `WEBHOOK_SECRET` |

The API uses tokens in a header rather than cookies, so cross-site request forgery does not apply.

## Secrets

Secrets are environment variables, kept in `.env`, which Git and the Docker build both ignore. To replace one, change it
and restart. Changing `JWT_SECRET` signs everyone out.

## Known limits

- `EVAL_ENABLED` and `DEMO_ENABLED` let anyone get accounts, including a demo admin. The evaluation needs them; real
  customers do not.
- Item prices come from the customer's request, because the brief has no menu API. A real service must look them up.
- Tokens cannot be cancelled early. Someone who copies one can use it until it expires.
- The website keeps the token in the browser tab's session storage, so malicious script on the page could read it.
- HTTPS is not built in. It must come from a proxy in front.
