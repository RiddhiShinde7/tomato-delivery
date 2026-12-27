import { act, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { fail, fakeBackend } from '../../test/fakeBackend';
import { renderSignedIn } from '../../test/renderSignedIn';
import { OfferCard } from './OfferCard';

const anOffer = (seconds) => ({
  offer_id: 5,
  order_id: 12,
  restaurant_name: 'Dosa Corner',
  pickup: { lat: 12.9634, lng: 77.5855 },
  dropoff: { lat: 12.9698, lng: 77.6005 },
  total: 260,
  expires_at: new Date(Date.now() + seconds * 1000).toISOString(),
});
const show = (props) =>
  renderSignedIn(<OfferCard offer={anOffer(30)} position={null} onChange={vi.fn()} {...props} />, { role: 'RIDER' });

test('counts down and cannot be accepted after the deadline', () => {
  vi.useFakeTimers();
  fakeBackend({});
  show({ offer: anOffer(2) });
  expect(screen.getByRole('button', { name: 'Accept' }).disabled).toBe(false);

  act(() => vi.advanceTimersByTime(2500));

  expect(screen.getByRole('button', { name: 'Offer expired' }).disabled).toBe(true);
});

test('refreshes even when accepting fails, so an old offer disappears', async () => {
  fakeBackend({ 'POST /api/riders/1/offers/5/accept': () => fail(409, 'OFFER_WITHDRAWN', 'The order was cancelled') });
  const onChange = vi.fn();
  show({ onChange });
  await userEvent.click(screen.getByRole('button', { name: 'Accept' }));

  expect((await screen.findByRole('alert')).textContent).toBe('The order was cancelled');
  expect(onChange).toHaveBeenCalledOnce();
});

test('says when the order is from the restaurant they are already going to', () => {
  fakeBackend({});
  show({ onTheWay: true });
  expect(screen.getByText(/Same restaurant/)).toBeDefined();
});
