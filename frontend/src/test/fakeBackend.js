import { vi } from 'vitest';

/**
 * Replaces fetch. Each route is 'METHOD /path': a value to answer with, or a function of the request.
 * Unknown routes answer 404, as the real backend does.
 */
export function fakeBackend(routes) {
  const calls = [];
  vi.stubGlobal('fetch', async (path, { method = 'GET', headers = {}, body } = {}) => {
    const call = { path, method, headers, body: body && JSON.parse(body) };
    calls.push(call);
    const route = routes[`${method} ${path}`];
    const answer = typeof route === 'function' ? route(call) : route;
    if (answer instanceof Response) return answer;
    return answer === undefined ? fail(404, 'NOT_FOUND', 'Not found') : Response.json(answer);
  });
  return calls;
}

export const fail = (status, code, message, details = []) =>
  Response.json({ error: { code, message, details } }, { status });

export function signInAs(role, name = 'Asha') {
  sessionStorage.setItem('tomato-user', JSON.stringify({ id: 1, name, role, token: 'test-token' }));
}
