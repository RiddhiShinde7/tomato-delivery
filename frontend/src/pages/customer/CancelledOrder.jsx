import { CircleCheck, Undo2 } from 'lucide-react';
import { Link } from 'react-router-dom';
import { formatMoney } from '../../lib/format';

/** Takes the map's place on a cancelled order: what happens to the money, and a way to order again. */
export function CancelledOrder({ order }) {
  const paid = order.payment_status === 'PAID';
  return (
    <section className="card refund">
      <span className="refund__icon">
        {paid ? <Undo2 size={24} aria-hidden="true" /> : <CircleCheck size={24} aria-hidden="true" />}
      </span>
      <div>
        <h2>{paid ? `${formatMoney(order.total)} will be refunded` : 'You were not charged'}</h2>
        <p>
          {paid
            ? 'The money goes back to the payment method you used, within 5 to 7 business days.'
            : 'This order was cancelled before you paid.'}
        </p>
      </div>
      <Link className="button" to="/app/customer">Choose another restaurant</Link>
    </section>
  );
}
