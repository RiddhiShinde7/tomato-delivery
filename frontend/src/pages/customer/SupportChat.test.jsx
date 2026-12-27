import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { fail, fakeBackend } from '../../test/fakeBackend';
import { anOrder } from '../../test/orders';
import { renderSignedIn } from '../../test/renderSignedIn';
import { SupportChat } from './SupportChat';

test('asks about this order and shows the answer', async () => {
  const calls = fakeBackend({ 'POST /api/support/ask': { answer: 'It is being cooked.' } });
  renderSignedIn(<SupportChat order={anOrder({ status: 'ACCEPTED' })} />);

  await userEvent.type(screen.getByLabelText('Your question'), 'How long?{Enter}');

  expect(await screen.findByText('It is being cooked.')).toBeDefined();
  expect(screen.getByText('How long?')).toBeDefined();
  expect(calls.find((call) => call.method === 'POST').body).toEqual({ order_id: 12, question: 'How long?' });
});

test('suggests refund questions for a cancelled order', () => {
  fakeBackend({});
  renderSignedIn(<SupportChat order={anOrder({ status: 'CANCELLED' })} />);
  expect(screen.getByRole('button', { name: 'When do I get my money back?' })).toBeDefined();
  expect(screen.queryByRole('button', { name: 'Where is my order?' })).toBeNull();
});

test('explains when too many questions were asked', async () => {
  fakeBackend({ 'POST /api/support/ask': () => fail(429, 'RATE_LIMITED', 'Too many requests, try again soon') });
  renderSignedIn(<SupportChat order={anOrder()} />);
  await userEvent.click(screen.getByRole('button', { name: 'Where is my order?' }));
  expect((await screen.findByRole('alert')).textContent).toContain('Too many requests');
});
