import { useOutletContext } from 'react-router-dom';
import { REASONS } from './DelayReasons';

const MAX_ROWS = 100;

export function LateOrdersPage() {
  const { late } = useOutletContext();
  return (
    <>
      <h1>Late orders</h1>
      {late.orders.length === 0 ? (
        <p className="card muted">Every order is on time.</p>
      ) : (
        <div className="card table-scroll">
          <table>
            <thead>
              <tr><th>Order</th><th>Reason</th><th>Late by</th></tr>
            </thead>
            <tbody>
              {late.orders.slice(0, MAX_ROWS).map((order) => (
                <tr key={order.order_id}>
                  <td>#{order.order_id}</td>
                  <td>{REASONS[order.reason]}</td>
                  <td>{formatLate(order.minutes_late)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {late.orders.length > MAX_ROWS && <p className="muted">Showing {MAX_ROWS} of {late.orders.length}.</p>}
    </>
  );
}

const formatLate = (minutes) => (minutes < 60 ? `${minutes} min` : `${Math.floor(minutes / 60)} h ${minutes % 60} min`);
