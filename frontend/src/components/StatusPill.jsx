import { describeStatus } from '../lib/orders';

export function StatusPill({ order }) {
  const { label, tone } = describeStatus(order);
  return <span className={`pill pill--${tone}`}>{label}</span>;
}
