import { expect, test } from 'vitest';
import { nextStop } from './useRiding';

const HERE = { lat: 12.97, lng: 77.59 };
const near = { status: 'PICKED_UP', pickup: { lat: 1, lng: 1 }, dropoff: { lat: 12.971, lng: 77.59 } };
const far = { status: 'PICKED_UP', pickup: { lat: 2, lng: 2 }, dropoff: { lat: 12.99, lng: 77.59 } };

test('collects every order before delivering any', () => {
  const waiting = { ...far, status: 'READY' };
  expect(nextStop([near, waiting], HERE)).toBe(waiting.pickup);
});

test('then delivers to the nearest customer first', () => {
  expect(nextStop([far, near], HERE)).toBe(near.dropoff);
});

test('has nowhere to go without deliveries', () => {
  expect(nextStop([], HERE)).toBeUndefined();
});
