import { expect, test, vi } from 'vitest';
import { fail, fakeBackend } from '../test/fakeBackend';
import { newIdempotencyKey, request } from './api';

test('sends the token and JSON body, and returns the answer', async () => {
  const calls = fakeBackend({ 'POST /api/orders': { id: 5 } });

  expect(await request('/api/orders', { method: 'POST', token: 'abc', body: { total: 1 } })).toEqual({ id: 5 });
  expect(calls[0].headers).toEqual({ Authorization: 'Bearer abc', 'Content-Type': 'application/json' });
  expect(calls[0].body).toEqual({ total: 1 });
});

test('turns an error answer into an error with its status, code and message', async () => {
  fakeBackend({ 'GET /x': () => fail(409, 'OFFER_EXPIRED', 'Too late') });
  await expect(request('/x')).rejects.toMatchObject({ status: 409, code: 'OFFER_EXPIRED', message: 'Too late' });
});

test('lists every invalid field', async () => {
  const details = [{ field: 'name', message: 'must not be blank' }, { field: 'email', message: 'is invalid' }];
  fakeBackend({ 'GET /x': () => fail(400, 'VALIDATION_FAILED', 'Some fields are invalid', details) });
  await expect(request('/x')).rejects.toThrow('name: must not be blank. email: is invalid');
});

test('explains a lost connection and a broken answer in plain words', async () => {
  vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')));
  await expect(request('/x')).rejects.toThrow('Check your connection');

  vi.stubGlobal('fetch', async () => new Response('<html>Bad gateway</html>', { status: 502 }));
  await expect(request('/x')).rejects.toThrow('Something went wrong');
});

test('every key is different, even on pages without randomUUID', () => {
  expect(newIdempotencyKey()).not.toBe(newIdempotencyKey());
  vi.stubGlobal('crypto', {});
  expect(newIdempotencyKey()).not.toBe(newIdempotencyKey());
});
