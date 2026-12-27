import { useCallback, useEffect, useRef, useState } from 'react';

/** Loads data now and then every few seconds. `refresh` loads it again straight away. */
export function usePolling(load, everyMs = 3000) {
  const [state, setState] = useState({ data: null, error: null });
  const latestLoad = useRef(load);
  useEffect(() => {
    latestLoad.current = load;
  });

  const refresh = useCallback(async () => {
    try {
      const data = await latestLoad.current();
      setState({ data, error: null });
    } catch (error) {
      setState((previous) => ({ ...previous, error })); // keep showing the last good data
    }
  }, []);

  useEffect(() => {
    refresh();
    const timer = setInterval(refresh, everyMs);
    return () => clearInterval(timer);
  }, [refresh, everyMs]);

  return { ...state, refresh };
}
