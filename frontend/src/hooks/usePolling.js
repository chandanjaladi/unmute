import { useCallback, useEffect, useRef, useState } from 'react';

// How often live screens ask the server for news. Short in tests so they don't wait.
export const POLL_MS = import.meta.env.MODE === 'test' ? 30 : 2000;

// Loads now, then every `ms` while `enabled`. `refresh()` loads at once (after an action, say).
// Voice calls will need a push channel; polling is enough for a timer and a few buttons.
export function usePolling(load, { ms = POLL_MS, enabled = true } = {}) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const loadRef = useRef(load);

  useEffect(() => {
    loadRef.current = load;
  });

  const refresh = useCallback(async () => {
    try {
      const next = await loadRef.current();
      setData(next);
      setError('');
      return next;
    } catch (err) {
      setError(err.message);
      return null;
    }
  }, []);

  useEffect(() => {
    if (!enabled) return undefined;
    let timer;
    let stopped = false;
    // Wait for each answer before scheduling the next, so slow replies don't pile up.
    const tick = async () => {
      await refresh();
      if (!stopped) timer = setTimeout(tick, ms);
    };
    tick();
    return () => {
      stopped = true;
      clearTimeout(timer);
    };
  }, [enabled, ms, refresh]);

  return { data, setData, error, refresh };
}

/** Milliseconds to add to Date.now() to get the server's time, from a response's serverNow. */
export const clockOffset = (view) => (view?.serverNow ? Date.parse(view.serverNow) - Date.now() : 0);
