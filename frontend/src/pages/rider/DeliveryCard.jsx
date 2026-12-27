import { ErrorNote } from '../../components/ErrorNote';
import { formatItems, formatKm } from '../../lib/format';
import { distanceKm } from '../../lib/geo';
import { useAction } from '../../lib/useAction';
import { useSession } from '../../session/SessionContext';

const ARRIVED_KM = 0.05;

export function DeliveryCard({ order, position, onChange }) {
  const { api } = useSession();
  const moveTo = useAction(async (status) => {
    await api(`/api/orders/${order.id}/status`, { method: 'POST', body: { status } });
    await onChange();
  });
  const collecting = order.status === 'READY';
  const km = position && distanceKm(position, collecting ? order.pickup : order.dropoff);

  return (
    <article className="delivery">
      <header>
        <h2>{collecting ? `Collect from ${order.restaurant_name}` : 'Deliver to the customer'}</h2>
        {km !== null && <strong>{km < ARRIVED_KM ? 'Arrived' : formatKm(km)}</strong>}
      </header>
      <p className="muted">Order #{order.id}: {formatItems(order.items)}</p>
      <button
        className="button button--wide"
        disabled={moveTo.busy}
        onClick={() => moveTo.run(collecting ? 'PICKED_UP' : 'DELIVERED')}
      >
        {collecting ? 'I have the food' : 'Delivered'}
      </button>
      <ErrorNote message={moveTo.error} />
    </article>
  );
}
