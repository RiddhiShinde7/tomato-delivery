import { expect, test } from 'vitest';
import { describeCancellation } from './cancellation';

const cancelled = (by, acceptedAt = null) =>
  describeCancellation({ restaurant_name: 'Dosa Corner', cancelled_by: by, timeline: { accepted_at: acceptedAt } });

test('a restaurant declines an order it never accepted, and cancels one it did', () => {
  expect(cancelled('RESTAURANT').step).toBe('Declined by Dosa Corner');
  expect(cancelled('RESTAURANT', '2026-12-24T09:45:00Z').step).toBe('Cancelled by Dosa Corner');
});

test('says when the customer cancelled it', () => {
  expect(cancelled('CUSTOMER').step).toBe('Cancelled by you');
});
