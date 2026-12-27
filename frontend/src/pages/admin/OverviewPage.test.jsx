import { render, screen, within } from '@testing-library/react';
import { MemoryRouter, Outlet, Route, Routes } from 'react-router-dom';
import { expect, test, vi } from 'vitest';
import { OverviewPage } from './OverviewPage';

vi.mock('../../components/CityMap', () => ({ CityMap: ({ dots }) => <div>{dots.map((dot) => dot.label)}</div> }));

const CITY = {
  orders_by_status: { PLACED: 2, READY: 3, DELIVERED: 40, CANCELLED: 5 },
  online_riders: [{ id: 7, location: { lat: 12, lng: 77 }, active_orders: 2, capacity: 2 }],
  late: { orders: [{}, {}], count_by_reason: { KITCHEN_SLOW: 1, WAITING_FOR_RIDER: 4 } },
  busy_areas: [],
};
const show = (changes) =>
  render(
    <MemoryRouter>
      <Routes>
        <Route element={<Outlet context={{ ...CITY, ...changes }} />}>
          <Route path="/" element={<OverviewPage />} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );

test('adds up the figures, leaving cancelled orders out', () => {
  show();
  const figure = (label) => screen.getByText(label).nextSibling.textContent;
  expect(figure('Orders in progress')).toBe('5');
  expect(figure('Delivered in 24 hours')).toBe('40');
  expect(figure('Running late')).toBe('2');
  expect(screen.getByText('Rider 7: 2 of 2 orders')).toBeDefined();
});

test('puts the most common reason for delays first', () => {
  show();
  expect(screen.getAllByRole('listitem').map((row) => row.textContent))
    .toEqual(['Waiting for a rider4', 'Kitchen running slow1']);
});

test('names the restaurants that are short of riders', () => {
  show({ busy_areas: [{ restaurant_id: 2, restaurant_name: 'Dosa Corner', level: 'SURGE', waiting_orders: 9, free_riders: 1 }] });
  const row = within(screen.getByRole('table')).getByText('Dosa Corner').closest('tr');
  expect(row.textContent).toBe('Dosa CornerSurge91');
});
