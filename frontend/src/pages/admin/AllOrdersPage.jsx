import { useOutletContext } from 'react-router-dom';
import { StatusPill } from '../../components/StatusPill';
import { formatMoney, formatTime } from '../../lib/format';

export function AllOrdersPage() {
  const { orders } = useOutletContext();
  return (
    <>
      <h1>All orders</h1>
      <p className="muted">The 50 newest orders.</p>
      <div className="card table-scroll">
        <table>
          <thead>
            <tr><th>Order</th><th>Restaurant</th><th>Rider</th><th>Placed</th><th>Total</th><th>Status</th></tr>
          </thead>
          <tbody>
            {orders.map((order) => (
              <tr key={order.id}>
                <td>#{order.id}</td>
                <td>{order.restaurant_name}</td>
                <td>{order.rider_id ?? 'None yet'}</td>
                <td>{formatTime(order.created_at)}</td>
                <td>{formatMoney(order.total)}</td>
                <td><StatusPill order={order} /></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
