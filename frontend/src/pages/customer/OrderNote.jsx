import { Info } from 'lucide-react';

/** Tells the customer what is happening now and who acts next. */
function describe(order) {
  const restaurant = order.restaurant_name;
  switch (order.status) {
    case 'PLACED':
      return order.payment_status === 'PAID'
        ? `${restaurant} can see your order now, and will accept or decline it. You can still cancel until they accept.`
        : `${restaurant} will get your order as soon as you pay.`;
    case 'ACCEPTED':
      return `${restaurant} accepted your order and is cooking it. We look for a rider as soon as it is ready.`;
    case 'READY':
      return order.rider_id
        ? `A rider accepted your order and is on the way to ${restaurant} to collect it.`
        : 'We are offering your order to the nearest rider. If they do not accept within 30 seconds, we ask the next one.';
    case 'PICKED_UP':
      return 'Your rider has your food. Follow them on the map below.';
    default:
      return null;
  }
}

export function OrderNote({ order }) {
  const text = describe(order);
  if (!text) return null;
  return (
    <p className="note" role="status">
      <Info size={20} aria-hidden="true" />
      {text}
    </p>
  );
}
