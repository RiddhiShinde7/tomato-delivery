import { useEffect, useState } from 'react';

const secondsUntil = (deadline) => Math.max(0, Math.ceil((new Date(deadline) - Date.now()) / 1000));

/** Counts down to a deadline, stopping at zero. */
export function useSecondsUntil(deadline) {
  const [seconds, setSeconds] = useState(() => secondsUntil(deadline));
  useEffect(() => {
    const timer = setInterval(() => setSeconds(secondsUntil(deadline)), 500);
    return () => clearInterval(timer);
  }, [deadline]);
  return seconds;
}
