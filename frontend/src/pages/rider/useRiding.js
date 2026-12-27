import { useEffect, useRef } from 'react';
import { CITY_CENTRE, distanceKm, moveTowards } from '../../lib/geo';
import { useStoredState } from '../../lib/useStoredState';
import { useSession } from '../../session/SessionContext';

const PING_MS = 3000;
/** Much faster than real traffic, so a delivery takes about a minute to try out. */
const KM_PER_PING = 0.12;

const randomStart = () => ({
  lat: CITY_CENTRE.lat + (Math.random() - 0.5) * 0.012,
  lng: CITY_CENTRE.lng + (Math.random() - 0.5) * 0.012,
});

/** Where the rider should head: collect everything first, then deliver to the nearest customer. */
export function nextStop(deliveries, position) {
  const toCollect = deliveries.find((order) => order.status === 'READY');
  if (toCollect) return toCollect.pickup;
  const dropoffs = deliveries.map((order) => order.dropoff);
  return dropoffs.sort((a, b) => distanceKm(position, a) - distanceKm(position, b))[0];
}

/** Stands in for the phone's GPS: sends a position every few seconds, moving towards the next stop. */
export function useRiding(deliveries) {
  const { api, user } = useSession();
  const [position, setPosition] = useStoredState('tomato-rider-position', null); // null means offline
  const online = position !== null;

  // The timer reads the newest values from here, so it does not restart every time they change.
  const latest = useRef({});
  useEffect(() => {
    latest.current = { position, deliveries };
  });

  useEffect(() => {
    if (!online) return undefined;
    const send = (body) =>
      api(`/api/riders/${user.id}/location`, { method: 'POST', body }).catch(() => {}); // the next ping tries again

    send(latest.current.position);
    const timer = setInterval(() => {
      const stop = nextStop(latest.current.deliveries, latest.current.position);
      const moved = stop ? moveTowards(latest.current.position, stop, KM_PER_PING) : latest.current.position;
      setPosition(moved);
      send(moved);
    }, PING_MS);
    return () => clearInterval(timer);
  }, [online, api, user.id, setPosition]);

  return {
    position,
    online,
    setPosition,
    goOnline: () => setPosition(randomStart()),
    goOffline: () => setPosition(null),
  };
}
