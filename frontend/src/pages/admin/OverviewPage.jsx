import { useOutletContext } from 'react-router-dom';
import { CityMap } from '../../components/CityMap';
import { DelayReasons } from './DelayReasons';

export function OverviewPage() {
  const data = useOutletContext();
  const count = (...statuses) => statuses.reduce((sum, status) => sum + (data.orders_by_status[status] ?? 0), 0);
  const figures = [
    { label: 'Orders in progress', value: count('PLACED', 'ACCEPTED', 'READY', 'PICKED_UP') },
    { label: 'Riders online', value: data.online_riders.length },
    { label: 'Running late', value: data.late.orders.length },
    { label: 'Delivered in 24 hours', value: count('DELIVERED') },
  ];

  return (
    <>
      <h1>Overview</h1>
      <dl className="figures">
        {figures.map(({ label, value }) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd>{value}</dd>
          </div>
        ))}
      </dl>
      <div className="split">
        <section className="card stack">
          <h2>Riders online</h2>
          <CityMap label="Riders online" dots={data.online_riders.map(toDot)} />
          <p className="legend">
            <span className="legend__dot legend__dot--free" /> Has room
            <span className="legend__dot legend__dot--busy" /> Full
          </p>
        </section>
        <section className="card stack">
          <h2>Why orders are late</h2>
          <DelayReasons counts={data.late.count_by_reason} />
        </section>
      </div>
      <BusyAreas areas={data.busy_areas} />
    </>
  );
}

/** Restaurants with more orders waiting than free riders nearby. */
function BusyAreas({ areas }) {
  return (
    <section className="card stack">
      <h2>Short of riders</h2>
      {areas.length === 0 ? (
        <p className="muted">Every area has enough riders.</p>
      ) : (
        <div className="table-scroll">
          <table>
            <thead>
              <tr><th>Restaurant</th><th>Level</th><th>Orders waiting nearby</th><th>Free riders</th></tr>
            </thead>
            <tbody>
              {areas.map((area) => (
                <tr key={area.restaurant_id}>
                  <td>{area.restaurant_name}</td>
                  <td>{area.level === 'SURGE' ? 'Surge' : 'Busy'}</td>
                  <td>{area.waiting_orders}</td>
                  <td>{area.free_riders}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

const toDot = ({ id, location, active_orders: carrying, capacity }) => ({
  id,
  position: location,
  tone: carrying < capacity ? 'free' : 'busy',
  label: `Rider ${id}: ${carrying} of ${capacity} orders`,
});
