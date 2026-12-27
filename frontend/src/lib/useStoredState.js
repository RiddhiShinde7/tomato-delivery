import { useEffect, useState } from 'react';

/** useState that survives a page reload. Each browser tab has its own copy. */
export function useStoredState(key, initial) {
  const [value, setValue] = useState(() => {
    const stored = sessionStorage.getItem(key);
    return stored ? JSON.parse(stored) : initial;
  });
  useEffect(() => {
    sessionStorage.setItem(key, JSON.stringify(value));
  }, [key, value]);
  return [value, setValue];
}
