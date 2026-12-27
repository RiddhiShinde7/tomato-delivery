import { expect, test, vi } from 'vitest';
import { parseEvents, readEventStream } from './eventStream';

test('reads events and keeps an unfinished one for later', () => {
  const { events, rest } = parseEvents('event:status\ndata:{"status":"READY"}\n\nevent:location\ndata:{"st');

  expect(events).toEqual([{ name: 'status', data: { status: 'READY' } }]);
  expect(rest).toBe('event:location\ndata:{"st');
});

test('ignores keep-alive comments', () => {
  expect(parseEvents(':keep-alive\n\n').events).toEqual([]);
});

test('puts events back together when the network splits them', async () => {
  const chunks = ['event:status\nda', 'ta:{"eta":5}\n', '\nevent:location\ndata:{"eta":4}\n\n'];
  const body = new ReadableStream({
    start(controller) {
      chunks.forEach((chunk) => controller.enqueue(new TextEncoder().encode(chunk)));
      controller.close();
    },
  });
  vi.stubGlobal('fetch', async () => new Response(body));
  const received = [];

  await readEventStream('/track', { token: 'abc', onEvent: (event) => received.push(event) });

  expect(received).toEqual([{ name: 'status', data: { eta: 5 } }, { name: 'location', data: { eta: 4 } }]);
});

test('fails when the backend refuses the stream', async () => {
  vi.stubGlobal('fetch', async () => new Response(null, { status: 403 }));
  await expect(readEventStream('/track', { token: 'abc', onEvent: () => {} })).rejects.toThrow('403');
});
