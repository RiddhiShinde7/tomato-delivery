// Simulates a busy evening: riders who move and deliver, and customers who order, pay and watch.
// Usage: node simulator/simulate.mjs [url]
// Settings: ORDERS, RIDERS, SECONDS (how long the orders are spread over), WEBHOOK_SECRET
import { createHmac } from 'node:crypto';

const BASE_URL = process.argv[2] ?? 'http://localhost:8080';
const ORDERS = Number(process.env.ORDERS ?? 200);
const RIDERS = Number(process.env.RIDERS ?? 100);
const SECONDS = Number(process.env.SECONDS ?? 40);
const WEBHOOK_SECRET = process.env.WEBHOOK_SECRET ?? 'whsec_aiopen_r2_test';
const CAPACITY = 2;
const PING_MS = 5000;
const STEP_DEGREES = 0.004; // how far a rider moves per ping, about 400 m
const GIVE_UP_AT = Date.now() + (SECONDS + 60) * 1000;

const CITY = { lat: 12.97, lng: 77.59 };
const nearby = () => ({
  lat: CITY.lat + (Math.random() - 0.5) * 0.02,
  lng: CITY.lng + (Math.random() - 0.5) * 0.02,
});
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

const stats = { ridersOf: new Map(), delivered: new Set(), waits: [], trackingEvents: 0, errors: {}, maxLoad: 0 };
const readyAt = new Map();

async function call(method, path, { token, body, headers } = {}) {
  const response = await fetch(BASE_URL + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }), ...headers },
    body: typeof body === 'string' ? body : body && JSON.stringify(body),
  });
  const json = await response.json();
  if (!response.ok) {
    const key = `${response.status} ${json.error?.code} ${method} ${path.replace(/\d+/g, ':id')}`;
    stats.errors[key] = (stats.errors[key] ?? 0) + 1;
  }
  return { ok: response.ok, json };
}

async function pay(order) {
  const body = JSON.stringify({
    id: `evt_${order.id}`,
    type: 'payment.succeeded',
    data: { order_id: order.id, amount: order.total },
  });
  const time = Math.floor(Date.now() / 1000);
  const signature = createHmac('sha256', WEBHOOK_SECRET).update(`${time}.${body}`).digest('hex');
  await call('POST', '/api/payments/webhook', { body, headers: { 'X-Signature': `t=${time},v1=${signature}` } });
}

async function track(orderId, token) {
  const response = await fetch(`${BASE_URL}/api/orders/${orderId}/track`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  const decoder = new TextDecoder();
  for await (const chunk of response.body) {
    stats.trackingEvents += decoder.decode(chunk).split('event:').length - 1;
  }
}

async function placeOrder(number, customer, restaurant) {
  await sleep((number / ORDERS) * SECONDS * 1000);
  const { ok, json: order } = await call('POST', '/api/orders', {
    token: customer.token,
    headers: { 'Idempotency-Key': `order-${number}` },
    body: {
      restaurant_id: restaurant.id,
      items: [{ name: 'Paneer roll', quantity: 1, price: 150 }],
      dropoff: nearby(),
    },
  });
  if (!ok) return;
  track(order.id, customer.token).catch(() => {}); // runs until the order is delivered

  await pay(order);
  await call('POST', `/api/orders/${order.id}/status`, { token: restaurant.token, body: { status: 'ACCEPTED' } });
  readyAt.set(order.id, Date.now());
  await call('POST', `/api/orders/${order.id}/status`, { token: restaurant.token, body: { status: 'READY' } });
}

async function ride(rider) {
  const { token } = rider;
  const position = nearby();
  const carrying = [];
  let lastPing = 0;

  while (stats.delivered.size < ORDERS && Date.now() < GIVE_UP_AT) {
    if (Date.now() - lastPing >= PING_MS) {
      position.lat += (Math.random() - 0.5) * STEP_DEGREES;
      position.lng += (Math.random() - 0.5) * STEP_DEGREES;
      await call('POST', `/api/riders/${rider.id}/location`, { token, body: position });
      lastPing = Date.now();
    }

    const { json } = await call('GET', `/api/riders/${rider.id}/offers`, { token });
    for (const offer of json.offers ?? []) {
      const accepted = await call('POST', `/api/riders/${rider.id}/offers/${offer.offer_id}/accept`, { token });
      if (accepted.ok) {
        stats.ridersOf.set(offer.order_id, [...(stats.ridersOf.get(offer.order_id) ?? []), rider.id]);
        stats.waits.push(Date.now() - readyAt.get(offer.order_id));
        carrying.push({ orderId: offer.order_id, deliverAt: Date.now() + 4000 + Math.random() * 6000 });
        stats.maxLoad = Math.max(stats.maxLoad, carrying.length);
      }
    }

    for (const trip of carrying.filter((t) => t.deliverAt <= Date.now())) {
      await call('POST', `/api/orders/${trip.orderId}/status`, { token, body: { status: 'PICKED_UP' } });
      const done = await call('POST', `/api/orders/${trip.orderId}/status`, { token, body: { status: 'DELIVERED' } });
      if (done.ok) stats.delivered.add(trip.orderId);
      carrying.splice(carrying.indexOf(trip), 1);
    }
    await sleep(1000);
  }
}

console.log(`Simulating ${ORDERS} orders and ${RIDERS} riders on ${BASE_URL}`);
const { ok, json: actors } = await call('POST', '/api/eval/actors', {
  body: { riders: RIDERS, restaurants: 10, customers: 50, near: CITY, rider_capacity: CAPACITY },
});
if (!ok) {
  console.error('Could not create actors. Is EVAL_ENABLED=true?', actors);
  process.exit(1);
}

await Promise.all([
  ...actors.riders.map(ride),
  ...Array.from({ length: ORDERS }, (_, i) => placeOrder(i, actors.customers[i % 50], actors.restaurants[i % 10])),
]);
await sleep(500); // let the last tracking events arrive

const doubleAssigned = [...stats.ridersOf.values()].filter((riders) => riders.length > 1).length;
const waits = stats.waits.sort((a, b) => a - b);
const seconds = (share) => ((waits[Math.floor((waits.length - 1) * share)] ?? 0) / 1000).toFixed(1);
console.table({
  'orders delivered': `${stats.delivered.size} of ${ORDERS}`,
  'orders given to two riders': doubleAssigned,
  'most orders on one rider': `${stats.maxLoad} (limit ${CAPACITY})`,
  'ready to accepted, typical': `${seconds(0.5)}s`,
  'ready to accepted, slowest': `${seconds(1)}s`,
  'live tracking events': stats.trackingEvents,
});
if (Object.keys(stats.errors).length) console.log('API errors:', stats.errors);

const passed = stats.delivered.size === ORDERS && doubleAssigned === 0 && stats.maxLoad <= CAPACITY;
console.log(passed ? 'PASSED' : 'FAILED');
process.exit(passed ? 0 : 1);
