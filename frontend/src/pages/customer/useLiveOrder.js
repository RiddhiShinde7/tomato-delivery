import { useCallback, useEffect, useState } from 'react';
import { readEventStream } from '../../lib/eventStream';
import { useSession } from '../../session/SessionContext';

const RECONNECT_MS = 2000;

/** Loads an order and keeps it up to date from the live tracking stream. */
export function useLiveOrder(orderId) {
  const { api, user } = useSession();
  const [order, setOrder] = useState(null);
  const [tracking, setTracking] = useState(null);
  const [error, setError] = useState(null);

  const reload = useCallback(
    () => api(`/api/orders/${orderId}`).then((loaded) => {
      setOrder(loaded);
      setError(null);
    }, (e) => setError(e.message)),
    [api, orderId],
  );

  useEffect(() => {
    const connection = new AbortController();
    let retry;
    let finished = false;

    function onEvent({ name, data }) {
      setTracking(data);
      finished = data.status === 'DELIVERED' || data.status === 'CANCELLED';
      if (name !== 'location') reload(); // a new step also changes the order's times
    }

    async function connect() {
      try {
        await readEventStream(`/api/orders/${orderId}/track`, {
          token: user.token,
          signal: connection.signal,
          onEvent,
        });
      } catch {
        // Lost the connection; try again below.
      }
      if (!finished && !connection.signal.aborted) retry = setTimeout(connect, RECONNECT_MS);
    }

    reload();
    connect();
    return () => {
      connection.abort();
      clearTimeout(retry);
    };
  }, [orderId, user.token, reload]);

  return { order, tracking, error, reload };
}
