/** An order as the API returns it, freshly placed and unpaid. */
export const anOrder = (changes = {}) => ({
  id: 12,
  status: 'PLACED',
  total: 260,
  payment_status: 'UNPAID',
  restaurant_id: 2,
  restaurant_name: 'Dosa Corner',
  pickup: { lat: 12.9634, lng: 77.5855 },
  dropoff: { lat: 12.9698, lng: 77.6005 },
  rider_id: null,
  items: [{ name: 'Ghee roast dosa', quantity: 2, price: 130 }],
  cancelled_by: null,
  created_at: '2026-12-24T09:45:00Z',
  updated_at: '2026-12-24T09:45:00Z',
  ...changes,
  timeline: { paid_at: null, accepted_at: null, cancelled_at: null, ...changes.timeline },
});
