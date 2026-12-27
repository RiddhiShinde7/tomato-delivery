import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { fakeBackend } from '../../test/fakeBackend';
import { anOrder } from '../../test/orders';
import { renderSignedIn } from '../../test/renderSignedIn';
import { OrderPage } from './OrderPage';

vi.mock('../../components/CityMap', () => ({ CityMap: ({ label }) => <div>{label}</div> }));

const PAID = '2026-12-24T09:46:00Z';
const LATER = '2026-12-24T09:50:00Z';

/** The order is already finished or its stream is silent, so nothing changes by itself. */
function openOrder(order, routes = {}) {
  const calls = fakeBackend({
    'GET /api/orders/12': order,
    'GET /api/orders/12/track': () => new Response(new ReadableStream()),
    'GET /api/demo': { password: 'x', accounts: [] },
    ...routes,
  });
  renderSignedIn(<OrderPage />, { path: '/app/customer/orders/:id', address: '/app/customer/orders/12' });
  return calls;
}

const progress = async () => (await screen.findByRole('heading', { name: 'Progress' })).closest('section');

test('a paid order declined by the restaurant shows who, when and the refund', async () => {
  openOrder(anOrder({
    status: 'CANCELLED', payment_status: 'PAID', cancelled_by: 'RESTAURANT',
    timeline: { paid_at: PAID, cancelled_at: LATER },
  }));

  const steps = within(await progress()).getAllByRole('listitem').map((step) => step.textContent);
  expect(steps).toHaveLength(3); // steps that will never happen are gone
  expect(steps[2]).toContain('Declined by Dosa Corner');
  expect(screen.getByRole('heading', { name: 'Dosa Corner declined your order' })).toBeDefined();
  expect(screen.getByText('₹260 will be refunded')).toBeDefined();
  expect(screen.getByText(/5 to 7 business days/)).toBeDefined();
  expect(screen.queryByText('Where your order is')).toBeNull();
});

test('an unpaid cancelled order never mentions a refund', async () => {
  openOrder(anOrder({ status: 'CANCELLED', cancelled_by: 'CUSTOMER', timeline: { cancelled_at: LATER } }));

  expect(await screen.findByText('You were not charged')).toBeDefined();
  expect(screen.queryByText(/refund/i)).toBeNull();
});

test('an active order shows all seven steps and marks the current one', async () => {
  openOrder(anOrder({ payment_status: 'PAID', timeline: { paid_at: PAID } }));

  const steps = within(await progress()).getAllByRole('listitem');
  expect(steps).toHaveLength(7);
  expect(steps.find((step) => step.getAttribute('aria-current')).textContent).toBe('Accepted by the restaurant');
  expect(screen.getByText(/can see your order now/)).toBeDefined();
});

test('paying loads the order again', async () => {
  let order = anOrder();
  openOrder(null, {
    'GET /api/orders/12': () => order,
    'POST /api/demo/orders/12/pay': () => {
      order = anOrder({ payment_status: 'PAID', timeline: { paid_at: PAID } });
      return order;
    },
  });
  await userEvent.click(await screen.findByRole('button', { name: 'Pay ₹260' }));

  expect(await screen.findByRole('heading', { name: 'Waiting for the restaurant' })).toBeDefined();
  expect(screen.queryByRole('button', { name: /Pay/ })).toBeNull();
});

test('customers can cancel only until the restaurant accepts', async () => {
  const calls = openOrder(anOrder(), { 'POST /api/orders/12/status': anOrder({ status: 'CANCELLED' }) });
  await userEvent.click(await screen.findByRole('button', { name: 'Cancel order' }));
  expect(calls.find((call) => call.method === 'POST').body).toEqual({ status: 'CANCELLED' });
});

test('there is no cancel button once the food is cooking', async () => {
  openOrder(anOrder({ status: 'ACCEPTED', payment_status: 'PAID', timeline: { paid_at: PAID, accepted_at: LATER } }));
  await progress();
  expect(screen.queryByRole('button', { name: 'Cancel order' })).toBeNull();
});
