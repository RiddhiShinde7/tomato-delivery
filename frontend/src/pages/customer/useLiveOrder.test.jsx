import { screen, waitFor } from '@testing-library/react';
import { expect, test } from 'vitest';
import { fakeBackend } from '../../test/fakeBackend';
import { anOrder } from '../../test/orders';
import { renderSignedIn } from '../../test/renderSignedIn';
import { useLiveOrder } from './useLiveOrder';

function Probe() {
  const { order, tracking } = useLiveOrder(12);
  return <p>{order?.status} {tracking?.eta_minutes}</p>;
}

/** Opens a stream the test can write events to. */
function startStream() {
  let controller;
  const body = new ReadableStream({ start: (c) => { controller = c; } });
  const send = (name, data) =>
    controller.enqueue(new TextEncoder().encode(`event:${name}\ndata:${JSON.stringify(data)}\n\n`));
  return { body, send, close: () => controller.close() };
}

test('follows the order live, and stops when it is delivered', async () => {
  const stream = startStream();
  let order = anOrder({ status: 'READY' });
  const calls = fakeBackend({
    'GET /api/orders/12': () => order,
    'GET /api/orders/12/track': () => new Response(stream.body),
  });
  renderSignedIn(<Probe />);
  await screen.findByText('READY');
  const loads = () => calls.filter((call) => call.path === '/api/orders/12').length;

  const before = loads();
  stream.send('location', { status: 'READY', eta_minutes: 9 });
  await screen.findByText('READY 9');
  expect(loads()).toBe(before); // a moving rider does not reload the order

  order = anOrder({ status: 'DELIVERED' });
  stream.send('status', { status: 'DELIVERED', eta_minutes: null });
  await screen.findByText('DELIVERED');
  stream.close();
  await new Promise((resolve) => setTimeout(resolve, 2200)); // longer than the reconnect delay
  expect(calls.filter((call) => call.path.endsWith('/track'))).toHaveLength(1);
});

test('reconnects after losing the connection', async () => {
  let connections = 0;
  fakeBackend({
    'GET /api/orders/12': anOrder({ status: 'READY' }),
    'GET /api/orders/12/track': () => {
      connections += 1;
      return connections === 1 ? new Response(null, { status: 502 }) : new Response(new ReadableStream());
    },
  });
  renderSignedIn(<Probe />);
  await waitFor(() => expect(connections).toBe(2), { timeout: 3000 });
});
