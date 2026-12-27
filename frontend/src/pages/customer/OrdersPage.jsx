import { Receipt } from 'lucide-react';
import { Link } from 'react-router-dom';
import { EmptyState } from '../../components/EmptyState';
import { ErrorNote } from '../../components/ErrorNote';
import { StatusPill } from '../../components/StatusPill';
import { formatItems, formatMoney, formatTime } from '../../lib/format';
import { usePolling } from '../../lib/usePolling';
import { useSession } from '../../session/SessionContext';

export function OrdersPage() {
  const { api } = useSession();
  const { data, error } = usePolling(() => api('/api/orders'));
  return (
    <>
      <h1>Your orders</h1>
      <ErrorNote message={error?.message} />
      {data?.orders.length === 0 && (
        <EmptyState Icon={Receipt} title="Nothing ordered yet">
          <Link to="/app/customer">Choose a restaurant</Link> to place your first order.
        </EmptyState>
      )}
      <ul className="stack">
        {data?.orders.map((order) => (
          <li key={order.id}>
            <Link className="card order-row" to={`/app/customer/orders/${order.id}`}>
              <span className="order-row__main">
                <strong>{order.restaurant_name}</strong>
                <span className="muted">{formatItems(order.items)}</span>
              </span>
              <StatusPill order={order} />
              <span className="muted order-row__meta">
                {formatTime(order.created_at)} · {formatMoney(order.total)}
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </>
  );
}
