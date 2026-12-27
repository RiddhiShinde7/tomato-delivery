import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { fail, fakeBackend } from '../../test/fakeBackend';
import { anOrder } from '../../test/orders';
import { renderSignedIn } from '../../test/renderSignedIn';
import { Ticket } from './Ticket';

const show = (order, onChange = vi.fn()) => {
  renderSignedIn(<Ticket order={anOrder(order)} onChange={onChange} />, { role: 'RESTAURANT' });
  return onChange;
};
const buttons = () => screen.queryAllByRole('button').map((button) => button.textContent);

test.each([
  [{ status: 'PLACED' }, ['Decline']], // not paid, so it cannot be accepted yet
  [{ status: 'PLACED', payment_status: 'PAID' }, ['Decline', 'Accept']],
  [{ status: 'ACCEPTED' }, ['Food is ready']],
  [{ status: 'READY' }, []],
  [{ status: 'PICKED_UP' }, []],
])('for %o the kitchen can press %o', (order, expected) => {
  fakeBackend({});
  show(order);
  expect(buttons()).toEqual(expected);
});

test('accepting tells the backend, then refreshes the board', async () => {
  const calls = fakeBackend({ 'POST /api/orders/12/status': anOrder({ status: 'ACCEPTED' }) });
  const onChange = show({ payment_status: 'PAID' });
  await userEvent.click(screen.getByRole('button', { name: 'Accept' }));

  expect(calls.find((call) => call.method === 'POST').body).toEqual({ status: 'ACCEPTED' });
  expect(onChange).toHaveBeenCalledOnce();
});

test('shows why it could not be accepted', async () => {
  fakeBackend({ 'POST /api/orders/12/status': () => fail(409, 'ILLEGAL_TRANSITION', 'The customer cancelled') });
  show({ payment_status: 'PAID' });
  await userEvent.click(screen.getByRole('button', { name: 'Accept' }));
  expect((await screen.findByRole('alert')).textContent).toBe('The customer cancelled');
});
