/** What each status is called on screen. "READY" splits in two once a rider has accepted. */
export function describeStatus(order) {
  switch (order.status) {
    case 'PLACED':
      return order.payment_status === 'PAID'
        ? { label: 'Waiting for restaurant', tone: 'wait' }
        : { label: 'Payment needed', tone: 'alert' };
    case 'ACCEPTED':
      return { label: 'Cooking', tone: 'active' };
    case 'READY':
      return order.rider_id
        ? { label: 'Rider collecting', tone: 'active' }
        : { label: 'Finding a rider', tone: 'wait' };
    case 'PICKED_UP':
      return { label: 'On the way', tone: 'active' };
    case 'DELIVERED':
      return { label: 'Delivered', tone: 'done' };
    default:
      return { label: 'Cancelled', tone: 'off' };
  }
}

export const isFinished = (order) => order.status === 'DELIVERED' || order.status === 'CANCELLED';
