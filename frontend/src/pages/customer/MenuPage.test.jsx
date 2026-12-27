import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { fail, fakeBackend } from '../../test/fakeBackend';
import { renderSignedIn } from '../../test/renderSignedIn';
import { MenuPage } from './MenuPage';

vi.mock('../../components/CityMap', () => ({ CityMap: ({ label }) => <div>{label}</div> }));

const RESTAURANTS = { restaurants: [{ id: 2, name: 'Dosa Corner', location: { lat: 12.96, lng: 77.58 }, extra_minutes: 0 }] };

const openMenu = (id = 2) =>
  renderSignedIn(<MenuPage />, { path: '/app/customer/restaurants/:id', address: `/app/customer/restaurants/${id}` });

test('retrying an order that failed cannot order twice, but changing it makes a new order', async () => {
  let attempts = 0;
  const calls = fakeBackend({
    'GET /api/restaurants': RESTAURANTS,
    'POST /api/orders': () => {
      attempts += 1;
      return attempts < 3 ? fail(503, 'UNAVAILABLE', 'Try again') : { id: 40 };
    },
  });
  openMenu();
  await userEvent.click(await screen.findByRole('button', { name: 'Add Masala dosa' }));
  await userEvent.click(screen.getByRole('button', { name: /Place order/ }));
  await screen.findByText('Try again');
  await userEvent.click(screen.getByRole('button', { name: /Place order/ }));
  await screen.findByText('Try again');
  await userEvent.click(screen.getByRole('button', { name: 'Add one more Masala dosa' }));
  await userEvent.click(screen.getByRole('button', { name: /Place order/ }));
  await screen.findByText('Another page');

  const keys = calls.filter((call) => call.method === 'POST').map((call) => call.headers['Idempotency-Key']);
  expect(keys[1]).toBe(keys[0]);
  expect(keys[2]).not.toBe(keys[0]);
});

test('adds up the basket and sends what was chosen', async () => {
  const calls = fakeBackend({ 'GET /api/restaurants': RESTAURANTS, 'POST /api/orders': { id: 40 } });
  openMenu();
  await userEvent.click(await screen.findByRole('button', { name: 'Add Masala dosa' }));
  await userEvent.click(screen.getByRole('button', { name: 'Add one more Masala dosa' }));
  await userEvent.click(screen.getByRole('button', { name: 'Add Idli sambar' }));
  await userEvent.click(screen.getByRole('button', { name: 'Place order · ₹300' }));
  await screen.findByText('Another page');

  expect(calls.find((call) => call.method === 'POST').body).toMatchObject({
    restaurant_id: 2,
    items: [{ name: 'Masala dosa', quantity: 2, price: 110 }, { name: 'Idli sambar', quantity: 1, price: 80 }],
  });
});

test('says when a restaurant does not exist', async () => {
  fakeBackend({ 'GET /api/restaurants': RESTAURANTS });
  openMenu(99);
  expect(await screen.findByText('This restaurant could not be found.')).toBeDefined();
});
