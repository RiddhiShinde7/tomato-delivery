import { ErrorNote } from '../../components/ErrorNote';
import { formatMoney } from '../../lib/format';
import { useAction } from '../../lib/useAction';
import { useSession } from '../../session/SessionContext';

/** One order, drawn like a printed kitchen slip. */
export function Ticket({ order, onChange }) {
  const { api } = useSession();
  const moveTo = useAction(async (status) => {
    await api(`/api/orders/${order.id}/status`, { method: 'POST', body: { status } });
    await onChange();
  });
  const note = describe(order);

  return (
    <article className="ticket">
      <header>
        <strong>#{order.id}</strong>
        <time dateTime={order.created_at}>{minutesSince(order.created_at)}</time>
      </header>
      <ul>
        {order.items.map((item, index) => (
          <li key={index}><strong>{item.quantity} ×</strong> {item.name}</li>
        ))}
      </ul>
      <p className="ticket__total">{formatMoney(order.total)}</p>
      {note && <p className="ticket__note">{note}</p>}
      {order.status === 'PLACED' && (
        <div className="actions">
          <button className="button button--quiet" disabled={moveTo.busy} onClick={() => moveTo.run('CANCELLED')}>
            Decline
          </button>
          {order.payment_status === 'PAID' && (
            <button className="button" disabled={moveTo.busy} onClick={() => moveTo.run('ACCEPTED')}>
              Accept
            </button>
          )}
        </div>
      )}
      {order.status === 'ACCEPTED' && (
        <button className="button button--wide" disabled={moveTo.busy} onClick={() => moveTo.run('READY')}>
          Food is ready
        </button>
      )}
      <ErrorNote message={moveTo.error} />
    </article>
  );
}

function describe(order) {
  if (order.status === 'PLACED' && order.payment_status !== 'PAID') {
    return 'The customer has not paid yet. You can accept once they do.';
  }
  if (order.status === 'READY') {
    return order.rider_id ? 'A rider is on the way to collect this.' : 'Asking nearby riders to collect this.';
  }
  if (order.status === 'PICKED_UP') return 'The rider has the food.';
  return null;
}

function minutesSince(date) {
  const minutes = Math.floor((Date.now() - new Date(date)) / 60000);
  if (minutes < 1) return 'Just now';
  return minutes < 60 ? `${minutes} min ago` : `${Math.floor(minutes / 60)} h ago`;
}
