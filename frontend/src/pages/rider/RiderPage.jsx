import { Account } from '../../components/Account';
import { CityMap } from '../../components/CityMap';
import { ErrorNote } from '../../components/ErrorNote';
import { Logo } from '../../components/Logo';
import { isFinished } from '../../lib/orders';
import { usePolling } from '../../lib/usePolling';
import { useSession } from '../../session/SessionContext';
import { DeliveryCard } from './DeliveryCard';
import { OfferCard } from './OfferCard';
import { useRiding } from './useRiding';

export function RiderPage() {
  const { api, user } = useSession();
  const { data, error, refresh } = usePolling(async () => {
    const [{ offers }, { orders }] = await Promise.all([
      api(`/api/riders/${user.id}/offers/details`),
      api('/api/orders'),
    ]);
    return { offers, deliveries: orders.filter((order) => !isFinished(order)).reverse() };
  }, 2000);
  const deliveries = data?.deliveries ?? [];
  const { position, online, setPosition, goOnline, goOffline } = useRiding(deliveries);
  const offers = online && data ? data.offers : [];
  const busy = deliveries.length > 0;

  return (
    <div className="portal theme-rider rider">
      <header className="rider__bar">
        <Logo portal="Rider" />
        <Account />
      </header>

      <div className="rider__map">
        <CityMap
          fillsScreen
          label="Your position and stops"
          markers={[
            ...(online ? [{ id: 'rider', kind: 'rider', position, label: 'You' }] : []),
            ...deliveries.map(toStop),
          ]}
          onPick={online && !busy ? setPosition : undefined}
        />
      </div>

      <main className="rider__panel">
        <button
          className="duty"
          role="switch"
          aria-checked={online}
          disabled={online && busy}
          onClick={online ? goOffline : goOnline}
        >
          <span>
            <strong>{online ? 'You are online' : 'You are offline'}</strong>
            <small>{describeSwitch(online, busy)}</small>
          </span>
          <span className="duty__switch" aria-hidden="true" />
        </button>
        <ErrorNote message={error?.message} />
        {offers.map((offer) => (
          <OfferCard
            key={offer.offer_id}
            offer={offer}
            position={position}
            onTheWay={deliveries.some((order) => order.status === 'READY' && isSamePlace(order.pickup, offer.pickup))}
            onChange={refresh}
          />
        ))}
        {deliveries.map((order) => (
          <DeliveryCard key={order.id} order={order} position={position} onChange={refresh} />
        ))}
        {online && (
          <p className="muted">
            {busy
              ? 'This position is simulated and moves to your next stop by itself.'
              : 'Looking for orders near you. This position is simulated, so tap the map to move.'}
          </p>
        )}
      </main>
    </div>
  );
}

function describeSwitch(online, busy) {
  if (!online) return 'Tap to start getting offers';
  return busy ? 'Finish your deliveries to go offline' : 'Tap to stop getting offers';
}

const isSamePlace = (a, b) => a.lat === b.lat && a.lng === b.lng;

const toStop = (order) =>
  order.status === 'READY'
    ? { id: `pickup-${order.id}`, kind: 'restaurant', position: order.pickup, label: order.restaurant_name }
    : { id: `dropoff-${order.id}`, kind: 'home', position: order.dropoff, label: `Customer, order #${order.id}` };
