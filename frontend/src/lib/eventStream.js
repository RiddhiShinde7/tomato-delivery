/**
 * Splits Server-Sent Events text into events. Network chunks can end mid-event, so the unfinished
 * part comes back as `rest`, to be put in front of the next chunk.
 */
export function parseEvents(text) {
  const blocks = text.split('\n\n');
  const rest = blocks.pop();
  const events = blocks.flatMap((block) => {
    const lines = block.split('\n');
    const data = lines.filter((line) => line.startsWith('data:')).map((line) => line.slice(5)).join('\n');
    const name = lines.find((line) => line.startsWith('event:'))?.slice(6).trim();
    return data ? [{ name, data: JSON.parse(data) }] : []; // keep-alive comments have no data
  });
  return { events, rest };
}

/** The browser's EventSource cannot send a token, so the stream is read with fetch instead. */
export async function readEventStream(path, { token, signal, onEvent }) {
  const response = await fetch(path, {
    headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
    signal,
  });
  if (!response.ok) throw new Error(`Stream failed with status ${response.status}`);

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = '';
  for (;;) {
    const { done, value } = await reader.read();
    if (done) return;
    const { events, rest } = parseEvents(buffer + value);
    buffer = rest;
    events.forEach(onEvent);
  }
}
