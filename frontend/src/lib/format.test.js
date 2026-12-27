import { expect, test } from 'vitest';
import { formatItems, formatKm, formatMoney } from './format';

test('shows paise only when there are some', () => {
  expect(formatMoney(260)).toBe('₹260');
  expect(formatMoney(150.5)).toBe('₹150.50');
  expect(formatMoney(125000)).toBe('₹1,25,000');
});

test('uses metres for short distances', () => {
  expect(formatKm(0.45)).toBe('450 m');
  expect(formatKm(2.345)).toBe('2.3 km');
});

test('lists what was ordered', () => {
  expect(formatItems([{ quantity: 2, name: 'Dosa' }, { quantity: 1, name: 'Vada' }])).toBe('2 × Dosa, 1 × Vada');
});
