/** An error returned by the backend, in its standard format. */
export class ApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

/** Calls the backend and returns the JSON, or throws an ApiError with a message fit to show. */
export async function request(path, { method = 'GET', token, body, headers } = {}) {
  let response;
  try {
    response = await fetch(path, {
      method,
      headers: {
        ...(body && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
        ...headers,
      },
      body: body && JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, 'OFFLINE', 'Could not reach Tomato. Check your connection and try again.');
  }
  const json = await response.json().catch(() => null);
  if (!response.ok) {
    const error = json?.error;
    const message = error?.details?.length
      ? error.details.map((detail) => `${detail.field}: ${detail.message}`).join('. ')
      : error?.message;
    throw new ApiError(response.status, error?.code, message ?? 'Something went wrong. Please try again.');
  }
  return json;
}

/** randomUUID only exists on secure pages, so a phone on http://192.168... needs the fallback. */
export function newIdempotencyKey() {
  return crypto.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}
