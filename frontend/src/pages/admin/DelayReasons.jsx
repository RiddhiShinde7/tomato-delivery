export const REASONS = {
  PAYMENT_PENDING: 'Payment not confirmed',
  RESTAURANT_SLOW_TO_ACCEPT: 'Restaurant slow to accept',
  KITCHEN_SLOW: 'Kitchen running slow',
  WAITING_FOR_RIDER: 'Waiting for a rider',
  RIDER_SLOW_TO_PICK_UP: 'Rider slow to pick up',
  RIDER_SLOW_TO_DELIVER: 'Rider slow to deliver',
};

/** How many late orders each reason explains, most common first. */
export function DelayReasons({ counts }) {
  const rows = Object.entries(counts).filter(([, count]) => count > 0).sort((a, b) => b[1] - a[1]);
  if (rows.length === 0) return <p className="muted">Every order is on time.</p>;
  const most = rows[0][1];
  return (
    <ul className="reasons">
      {rows.map(([reason, count]) => (
        <li key={reason}>
          <span>{REASONS[reason]}</span>
          <strong>{count}</strong>
          <span className="reasons__bar" style={{ width: `${(count / most) * 100}%` }} aria-hidden="true" />
        </li>
      ))}
    </ul>
  );
}
