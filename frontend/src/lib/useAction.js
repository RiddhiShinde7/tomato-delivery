import { useState } from 'react';

/** Runs a button's action, tracking whether it is busy and what went wrong. */
export function useAction(action) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function run(...args) {
    setBusy(true);
    setError(null);
    try {
      await action(...args);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return { run, busy, error };
}
