import { Account } from '../../components/Account';
import { ErrorNote } from '../../components/ErrorNote';
import { Logo } from '../../components/Logo';
import { StatusPill } from '../../components/StatusPill';
import { formatMoney, formatTime } from '../../lib/format';
import { isFinished } from '../../lib/orders';
import { usePolling } from '../../lib/usePolling';
import { useSession } from '../../session/SessionContext';
import { Ticket } from './Ticket';

const COLUMNS = [
  { id: 'new', title: 'New', empty: 'New orders appear here by themselves.', statuses: ['PLACED'] },
  { id: 'cooking', title: 'Cooking', empty: 'Nothing on the stove.', statuses: ['ACCEPTED'] },
  { id: 'ready', title: 'Ready', empty: 'Nothing waiting for a rider.', statuses: ['READY', 'PICKED_UP'] },
];

export function KitchenPage() {
  const { api, user } = useSession();
  const { data, error, refresh } = usePolling(() => api('/api/orders'));
  const active = data?.orders.filter((order) => !isFinished(order)).reverse(); // oldest first
  const finished = data?.orders.filter(isFinished) ?? [];

  return (
    <div className="portal theme-kitchen">
      <header className="kitchen-bar">
        <Logo portal="Kitchen" />
        <Account />
      </header>
      <main className="kitchen">
        <h1 className="visually-hidden">Orders for {user.name}</h1>
        <ErrorNote message={error?.message} />
        {active && (
          <div className="board">
            {COLUMNS.map(({ id, title, empty, statuses }) => {
              const orders = active.filter((order) => statuses.includes(order.status));
              return (
                <section key={id} className={`lane lane--${id}`}>
                  <h2>{title} <span>{orders.length}</span></h2>
                  {orders.length === 0 && <p className="lane__empty">{empty}</p>}
                  {orders.map((order) => <Ticket key={order.id} order={order} onChange={refresh} />)}
                </section>
              );
            })}
          </div>
        )}
        {finished.length > 0 && <FinishedOrders orders={finished.slice(0, 10)} />}
      </main>
    </div>
  );
}

function FinishedOrders({ orders }) {
  return (
    <section>
      <h2>Finished</h2>
      <ul className="card rows">
        {orders.map((order) => (
          <li key={order.id}>
            <strong>#{order.id}</strong>
            <span className="muted">{formatTime(order.updated_at)}</span>
            <span>{formatMoney(order.total)}</span>
            <StatusPill order={order} />
          </li>
        ))}
      </ul>
    </section>
  );
}
