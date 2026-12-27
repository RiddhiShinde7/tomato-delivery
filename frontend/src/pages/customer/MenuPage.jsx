import { ArrowLeft, Minus, Plus, ShoppingBag } from 'lucide-react';
import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { CityMap } from '../../components/CityMap';
import { ErrorNote } from '../../components/ErrorNote';
import { FoodArt } from '../../components/FoodArt';
import { newIdempotencyKey } from '../../lib/api';
import { formatMoney } from '../../lib/format';
import { menuFor } from '../../lib/menus';
import { useAction } from '../../lib/useAction';
import { usePolling } from '../../lib/usePolling';
import { useSession } from '../../session/SessionContext';
import { useDropoff } from './useDropoff';

export function MenuPage() {
  const { id } = useParams();
  const { api } = useSession();
  const { data, error } = usePolling(() => api('/api/restaurants'), 30000);
  const restaurant = data?.restaurants.find((r) => r.id === Number(id));

  return (
    <>
      <Link className="back" to="/app/customer">
        <ArrowLeft size={18} aria-hidden="true" /> All restaurants
      </Link>
      <ErrorNote message={error?.message ?? (data && !restaurant ? 'This restaurant could not be found.' : null)} />
      {restaurant && <Menu restaurant={restaurant} />}
    </>
  );
}

function Menu({ restaurant }) {
  const { cuisine, colour, dish, items } = menuFor(restaurant.name);
  const [quantities, setQuantities] = useState({}); // by dish name
  const basket = items.filter((item) => quantities[item.name] > 0)
    .map((item) => ({ name: item.name, price: item.price, quantity: quantities[item.name] }));

  const change = (name, by) => setQuantities((all) => ({ ...all, [name]: Math.max(0, (all[name] ?? 0) + by) }));

  return (
    <div className="split">
      <section>
        <header className="menu-head" style={{ background: colour }}>
          <div>
            <h1>{restaurant.name}</h1>
            <p>{cuisine}</p>
          </div>
          <FoodArt dish={dish} />
        </header>
        <ul className="menu">
          {items.map((item) => (
            <li key={item.name} className="menu__item">
              <div>
                <h2>
                  <span className={item.veg ? 'veg' : 'veg veg--non'} role="img" aria-label={item.veg ? 'Vegetarian' : 'Non-vegetarian'} />
                  {item.name}
                </h2>
                <p className="muted">{item.about}</p>
                <p className="menu__price">{formatMoney(item.price)}</p>
              </div>
              <Quantity name={item.name} value={quantities[item.name] ?? 0} onChange={(by) => change(item.name, by)} />
            </li>
          ))}
        </ul>
        {basket.length > 0 && (
          <a className="button basket-jump" href="#basket">
            View order · {formatMoney(totalOf(basket))}
          </a>
        )}
      </section>
      <Basket restaurant={restaurant} basket={basket} />
    </div>
  );
}

function Quantity({ name, value, onChange }) {
  if (value === 0) {
    return (
      <button className="button button--quiet button--small" aria-label={`Add ${name}`} onClick={() => onChange(1)}>
        Add
      </button>
    );
  }
  return (
    <div className="quantity">
      <button aria-label={`Remove one ${name}`} onClick={() => onChange(-1)}>
        <Minus size={16} />
      </button>
      <span aria-live="polite">{value}</span>
      <button aria-label={`Add one more ${name}`} disabled={value >= 20} onClick={() => onChange(1)}>
        <Plus size={16} />
      </button>
    </div>
  );
}

const totalOf = (basket) => basket.reduce((sum, item) => sum + item.price * item.quantity, 0);

function Basket({ restaurant, basket }) {
  const { api } = useSession();
  const navigate = useNavigate();
  const [dropoff, setDropoff] = useDropoff();
  const total = totalOf(basket);

  // One key per version of the order, so pressing the button again after an error cannot order twice.
  const contents = JSON.stringify([restaurant.id, basket, dropoff]);
  // contents is listed so that a changed order gets a new key.
  const idempotencyKey = useMemo(() => newIdempotencyKey(), [contents]);

  const placeOrder = useAction(async () => {
    const order = await api('/api/orders', {
      method: 'POST',
      headers: { 'Idempotency-Key': idempotencyKey },
      body: { restaurant_id: restaurant.id, items: basket, dropoff },
    });
    navigate(`/app/customer/orders/${order.id}`);
  });

  return (
    <aside className="card basket" id="basket">
      <h2>Your order</h2>
      {basket.length === 0 ? (
        <p className="muted basket__empty">
          <ShoppingBag size={20} aria-hidden="true" /> Add a dish to get started.
        </p>
      ) : (
        <>
          <ul className="lines">
            {basket.map((item) => (
              <li key={item.name}>
                <span>{item.quantity} × {item.name}</span>
                <span>{formatMoney(item.price * item.quantity)}</span>
              </li>
            ))}
            <li className="lines__total">
              <span>Total</span>
              <span>{formatMoney(total)}</span>
            </li>
          </ul>
          <p className="field__label">Deliver to: tap the map to move the pin</p>
          <CityMap
            label="Choose where to deliver"
            markers={[
              { id: 'home', kind: 'home', position: dropoff, label: 'Deliver here' },
              { id: 'restaurant', kind: 'restaurant', position: restaurant.location, label: restaurant.name },
            ]}
            onPick={setDropoff}
          />
          <ErrorNote message={placeOrder.error} />
          <button className="button button--wide" disabled={placeOrder.busy} onClick={() => placeOrder.run()}>
            {placeOrder.busy ? 'Placing order…' : `Place order · ${formatMoney(total)}`}
          </button>
        </>
      )}
    </aside>
  );
}
