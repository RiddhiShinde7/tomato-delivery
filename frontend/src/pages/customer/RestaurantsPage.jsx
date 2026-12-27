import { Search, Store } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { EmptyState } from '../../components/EmptyState';
import { ErrorNote } from '../../components/ErrorNote';
import { FoodArt } from '../../components/FoodArt';
import { formatKm } from '../../lib/format';
import { distanceKm } from '../../lib/geo';
import { menuFor } from '../../lib/menus';
import { usePolling } from '../../lib/usePolling';
import { useSession } from '../../session/SessionContext';
import { useDropoff } from './useDropoff';

export function RestaurantsPage() {
  const { api, user } = useSession();
  const [dropoff] = useDropoff();
  const [search, setSearch] = useState('');
  const { data, error } = usePolling(() => api('/api/restaurants'), 30000);

  const restaurants = data?.restaurants
    .map((restaurant) => ({
      ...restaurant,
      menu: menuFor(restaurant.name),
      km: distanceKm(restaurant.location, dropoff),
    }))
    .filter((restaurant) => matches(restaurant, search))
    .sort((a, b) => a.km - b.km);

  return (
    <>
      <section className="hero">
        <div className="hero__text">
          <h1>What are you hungry for, {user.name}?</h1>
          <label className="search">
            <Search size={20} aria-hidden="true" />
            <input
              type="search"
              aria-label="Search dishes and restaurants"
              placeholder="Try dosa, biryani or pizza"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </label>
        </div>
        <div className="hero__food">
          <FoodArt dish="curry" />
          <FoodArt dish="pizza" />
          <FoodArt dish="dosa" />
        </div>
      </section>

      <h2 className="section-title">{search ? 'Matching restaurants' : 'Restaurants near you'}</h2>
      <ErrorNote message={error?.message} />
      {restaurants?.length === 0 && (
        <EmptyState Icon={Store} title={search ? `Nothing found for “${search}”` : 'No restaurants yet'}>
          {search ? 'Try another dish or restaurant name.' : 'Restaurants appear here as soon as they register.'}
        </EmptyState>
      )}
      <ul className="restaurants">
        {restaurants?.map((restaurant) => (
          <RestaurantCard key={restaurant.id} restaurant={restaurant} />
        ))}
      </ul>
    </>
  );
}

function matches({ name, menu }, search) {
  const words = [name, menu.cuisine, ...menu.items.map((item) => item.name)].join(' ').toLowerCase();
  return words.includes(search.trim().toLowerCase());
}

function RestaurantCard({ restaurant }) {
  const { cuisine, colour, dish, items } = restaurant.menu;
  const cheapest = Math.min(...items.map((item) => item.price));
  return (
    <li>
      <Link className="restaurant" to={`/app/customer/restaurants/${restaurant.id}`}>
        <span className="restaurant__picture" style={{ background: colour }}>
          <FoodArt dish={dish} />
        </span>
        <span className="restaurant__text">
          <strong>{restaurant.name}</strong>
          <span className="muted">{cuisine}</span>
          <span className="muted">
            {formatKm(restaurant.km)} away · dishes from ₹{cheapest}
          </span>
          {restaurant.extra_minutes > 0 && (
            <span className="restaurant__busy">Busy now: allow {restaurant.extra_minutes} extra minutes</span>
          )}
        </span>
      </Link>
    </li>
  );
}
