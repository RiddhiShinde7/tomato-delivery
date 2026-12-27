import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, expect, test } from 'vitest';
import { fakeBackend } from '../../test/fakeBackend';
import { renderSignedIn } from '../../test/renderSignedIn';
import { RestaurantsPage } from './RestaurantsPage';

beforeEach(() => {
  fakeBackend({
    'GET /api/restaurants': {
      restaurants: [
        { id: 3, name: 'Napoli Slice', location: { lat: 12.9784, lng: 77.6408 }, surge: 'NORMAL', extra_minutes: 0 },
        { id: 2, name: 'Dosa Corner', location: { lat: 12.9634, lng: 77.5855 }, surge: 'SURGE', extra_minutes: 10 },
      ],
    },
  });
  renderSignedIn(<RestaurantsPage />);
});

const names = () => screen.getAllByRole('listitem').map((card) => card.querySelector('strong').textContent);

test('lists the nearest first, and warns only about the busy ones', async () => {
  const warning = await screen.findByText('Busy now: allow 10 extra minutes');
  expect(warning.closest('li').textContent).toContain('Dosa Corner');
  expect(screen.getAllByText(/Busy now/)).toHaveLength(1);
  expect(names()).toEqual(['Dosa Corner', 'Napoli Slice']);
});

test('search finds dishes as well as restaurants', async () => {
  await screen.findByText('Napoli Slice');
  await userEvent.type(screen.getByRole('searchbox'), 'idli');
  expect(names()).toEqual(['Dosa Corner']);

  await userEvent.clear(screen.getByRole('searchbox'));
  await userEvent.type(screen.getByRole('searchbox'), 'sushi');
  expect(screen.getByText('Nothing found for “sushi”')).toBeDefined();
});
