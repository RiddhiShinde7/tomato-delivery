import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { expect, test, vi } from 'vitest';
import { App } from './App';
import { SessionProvider } from './session/SessionContext';
import { fail, fakeBackend, signInAs } from './test/fakeBackend';

vi.mock('./components/CityMap', () => ({ CityMap: ({ label }) => <div>{label}</div> }));

const DEMO = { password: 'demo-password', accounts: [{ role: 'RESTAURANT', name: 'Dosa Corner', email: 'dosa@demo' }] };

const open = (address) =>
  render(
    <MemoryRouter initialEntries={[address]}>
      <SessionProvider><App /></SessionProvider>
    </MemoryRouter>,
  );

test('visitors who are not signed in always get the sign-in page', async () => {
  fakeBackend({});
  open('/app/admin/orders');
  expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeDefined();
});

test('people cannot open another role\'s portal', async () => {
  fakeBackend({ 'GET /api/orders': { orders: [] } });
  signInAs('RESTAURANT', 'Dosa Corner');
  open('/app/admin');
  expect(await screen.findByRole('heading', { name: 'Orders for Dosa Corner' })).toBeDefined();
});

test('quick sign-in opens that person\'s portal', async () => {
  const calls = fakeBackend({
    'GET /api/demo': DEMO,
    'POST /api/auth/login': { id: 2, name: 'Dosa Corner', role: 'RESTAURANT', token: 'abc' },
    'GET /api/orders': { orders: [] },
  });
  open('/');
  await userEvent.click(await screen.findByRole('button', { name: /Dosa Corner/ }));

  expect(await screen.findByRole('heading', { name: 'Orders for Dosa Corner' })).toBeDefined();
  expect(calls.find((call) => call.path === '/api/auth/login').body)
    .toEqual({ email: 'dosa@demo', password: 'demo-password' });
});

test('without the demo, there is no quick sign-in', async () => {
  fakeBackend({});
  open('/');
  await screen.findByRole('heading', { name: 'Sign in' });
  expect(screen.queryByText('Quick sign-in')).toBeNull();
});

test('a wrong password shows why, and keeps the form', async () => {
  fakeBackend({ 'POST /api/auth/login': () => fail(401, 'INVALID_CREDENTIALS', 'Wrong email or password') });
  open('/');
  await userEvent.type(await screen.findByLabelText('Email'), 'a@b.com');
  await userEvent.type(screen.getByLabelText('Password'), 'wrong');
  await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
  expect((await screen.findByRole('alert')).textContent).toBe('Wrong email or password');
});

test('an expired session goes back to the sign-in page', async () => {
  fakeBackend({ 'GET /api/orders': () => fail(401, 'UNAUTHORIZED', 'A valid access token is required') });
  signInAs('RESTAURANT');
  open('/app/restaurant');
  expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeDefined();
  expect(JSON.parse(sessionStorage.getItem('tomato-user'))).toBeNull();
});
