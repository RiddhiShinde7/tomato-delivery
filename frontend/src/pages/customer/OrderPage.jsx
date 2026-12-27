import { ArrowLeft, Check, X } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { CityMap } from '../../components/CityMap';
import { ErrorNote } from '../../components/ErrorNote';
import { formatMoney, formatTime } from '../../lib/format';
import { useAction } from '../../lib/useAction';
import { useSession } from '../../session/SessionContext';
import { describeCancellation } from './cancellation';
import { CancelledOrder } from './CancelledOrder';
import { OrderNote } from './OrderNote';
import { SupportChat } from './SupportChat';
import { useLiveOrder } from './useLiveOrder';

export function OrderPage() {
  const { id } = useParams();
  const { order, tracking, error, reload } = useLiveOrder(id);

  return (
    <>
      <Link className="back" to="/app/customer/orders">
        <ArrowLeft size={18} aria-hidden="true" /> Your orders
      </Link>
      <ErrorNote message={error} />
      {order && (
        <div className="split">
          <div className="stack">
            <Headline order={order} tracking={tracking} />
            <Payment order={order} onChange={reload} />
            <OrderNote order={order} />
            {order.status === 'CANCELLED' ? (
              <CancelledOrder order={order} />
            ) : (
              <OrderMap order={order} tracking={tracking} />
            )}
          </div>
          <div className="stack">
            <Progress order={order} />
            <Summary order={order} onChange={reload} />
            <SupportChat order={order} />
          </div>
        </div>
      )}
    </>
  );
}

const HEADLINES = {
  PLACED: 'Waiting for the restaurant',
  ACCEPTED: 'Your food is being cooked',
  READY: 'Your food is ready',
  PICKED_UP: 'Your food is on its way',
  DELIVERED: 'Delivered. Enjoy your meal!',
};

function headlineFor(order) {
  if (order.status === 'CANCELLED') return describeCancellation(order).headline;
  if (order.status === 'PLACED' && order.payment_status !== 'PAID') return 'Pay to send your order';
  return HEADLINES[order.status];
}

function Headline({ order, tracking }) {
  const unpaid = order.status === 'PLACED' && order.payment_status !== 'PAID';
  const minutes = tracking?.eta_minutes;
  return (
    <section className="headline" aria-live="polite">
      <div>
        <p className="muted">{order.restaurant_name} · Order #{order.id}</p>
        <h1>{headlineFor(order)}</h1>
      </div>
      {minutes && !unpaid && (
        <p className="eta">
          <strong>{minutes}</strong> min
          <small>until it arrives</small>
        </p>
      )}
    </section>
  );
}

function Payment({ order, onChange }) {
  const { api, demo } = useSession();
  const pay = useAction(async () => {
    await api(`/api/demo/orders/${order.id}/pay`, { method: 'POST' });
    await onChange();
  });
  if (order.status !== 'PLACED' || order.payment_status === 'PAID') return null;
  if (!demo) return null;

  return (
    <section className="card pay">
      <button className="button button--wide" disabled={pay.busy} onClick={() => pay.run()}>
        {pay.busy ? 'Paying…' : `Pay ${formatMoney(order.total)}`}
      </button>
      <p className="muted">Test payment. No money is taken.</p>
      <ErrorNote message={pay.error} />
    </section>
  );
}

function OrderMap({ order, tracking }) {
  const markers = [
    { id: 'restaurant', kind: 'restaurant', position: order.pickup, label: order.restaurant_name },
    { id: 'home', kind: 'home', position: order.dropoff, label: 'You' },
  ];
  if (tracking?.rider_location) {
    markers.push({ id: 'rider', kind: 'rider', position: tracking.rider_location, label: 'Your rider' });
  }
  return <CityMap label="Where your order is" markers={markers} />;
}

function Progress({ order }) {
  const { timeline } = order;
  const steps = [
    { name: 'Order placed', at: order.created_at },
    { name: 'Payment received', at: timeline.paid_at },
    { name: 'Accepted by the restaurant', at: timeline.accepted_at },
    { name: 'Food ready', at: timeline.ready_at },
    { name: 'Rider found', at: timeline.assigned_at },
    { name: 'Picked up', at: timeline.picked_up_at },
    { name: 'Delivered', at: timeline.delivered_at },
  ];
  const cancelled = order.status === 'CANCELLED';
  const shown = cancelled ? steps.filter((step) => step.at) : steps; // the other steps will never happen
  const current = shown.findIndex((step) => !step.at);
  return (
    <section className="card">
      <h2>Progress</h2>
      <ol className="progress">
        {shown.map((step, index) => (
          <li
            key={step.name}
            className={step.at ? 'is-done' : index === current ? 'is-current' : ''}
            aria-current={index === current ? 'step' : undefined}
          >
            <span className="progress__mark">{step.at && <Check size={14} strokeWidth={3} aria-label="Done" />}</span>
            {step.name}
            {step.at && <time dateTime={step.at}>{formatTime(step.at)}</time>}
          </li>
        ))}
        {cancelled && (
          <li className="is-cancelled">
            <span className="progress__mark"><X size={14} strokeWidth={3} aria-hidden="true" /></span>
            {describeCancellation(order).step}
            <time dateTime={timeline.cancelled_at}>{formatTime(timeline.cancelled_at)}</time>
          </li>
        )}
      </ol>
    </section>
  );
}

function Summary({ order, onChange }) {
  const { api } = useSession();
  const cancel = useAction(async () => {
    await api(`/api/orders/${order.id}/status`, { method: 'POST', body: { status: 'CANCELLED' } });
    await onChange();
  });
  return (
    <section className="card">
      <h2>Items</h2>
      <ul className="lines">
        {order.items.map((item, index) => (
          <li key={index}>
            <span>{item.quantity} × {item.name}</span>
            <span>{formatMoney(item.price * item.quantity)}</span>
          </li>
        ))}
        <li className="lines__total">
          <span>Total</span>
          <span>{formatMoney(order.total)}</span>
        </li>
      </ul>
      {order.status === 'PLACED' && (
        <button className="button button--quiet button--wide" disabled={cancel.busy} onClick={() => cancel.run()}>
          Cancel order
        </button>
      )}
      <ErrorNote message={cancel.error} />
    </section>
  );
}
