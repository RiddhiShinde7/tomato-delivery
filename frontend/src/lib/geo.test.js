import { expect, test } from 'vitest';
import { distanceKm, moveTowards } from './geo';

const start = { lat: 12.97, lng: 77.59 };
const end = { lat: 12.98, lng: 77.6 };

test('moves by the requested distance', () => {
  const moved = moveTowards(start, end, 0.5);
  expect(distanceKm(start, moved)).toBeCloseTo(0.5, 2);
});

test('stops at the target instead of passing it', () => {
  expect(moveTowards(start, end, 100)).toEqual(end);
});
