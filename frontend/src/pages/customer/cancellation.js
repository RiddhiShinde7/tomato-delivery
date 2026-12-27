/** Says who ended an order. A restaurant that never accepted it "declined" it. */
export function describeCancellation(order) {
  switch (order.cancelled_by) {
    case 'CUSTOMER':
      return { headline: 'You cancelled this order', step: 'Cancelled by you' };
    case 'RESTAURANT':
      return order.timeline.accepted_at
        ? { headline: `${order.restaurant_name} cancelled your order`, step: `Cancelled by ${order.restaurant_name}` }
        : { headline: `${order.restaurant_name} declined your order`, step: `Declined by ${order.restaurant_name}` };
    case 'ADMIN':
      return { headline: 'Tomato cancelled your order', step: 'Cancelled by Tomato' };
    default:
      return { headline: 'This order was cancelled', step: 'Order cancelled' };
  }
}
