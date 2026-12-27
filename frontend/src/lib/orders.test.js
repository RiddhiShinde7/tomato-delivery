import { expect, test } from 'vitest';
import { anOrder } from '../test/orders';
import { describeStatus, isFinished } from './orders';

test.each([
  [{ status: 'PLACED' }, 'Payment needed'],
  [{ status: 'PLACED', payment_status: 'PAID' }, 'Waiting for restaurant'],
  [{ status: 'ACCEPTED' }, 'Cooking'],
  [{ status: 'READY' }, 'Finding a rider'],
  [{ status: 'READY', rider_id: 7 }, 'Rider collecting'],
  [{ status: 'PICKED_UP' }, 'On the way'],
  [{ status: 'DELIVERED' }, 'Delivered'],
  [{ status: 'CANCELLED' }, 'Cancelled'],
])('%o is shown as "%s"', (order, label) => {
  expect(describeStatus(anOrder(order)).label).toBe(label);
});

test('only delivered and cancelled orders are finished', () => {
  const finished = ['PLACED', 'ACCEPTED', 'READY', 'PICKED_UP', 'DELIVERED', 'CANCELLED']
    .filter((status) => isFinished({ status }));
  expect(finished).toEqual(['DELIVERED', 'CANCELLED']);
});
