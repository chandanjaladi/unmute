import { useCallback, useEffect, useRef, useState } from 'react';

/** How often live screens ask the server for news, in milliseconds. Short in tests so they don't wait. */
export const POLL_MS = import.meta.env.MODE === 'test' ? 30 : 2000;

/**
 * Loads something now, then again every `ms` while `enabled`, waiting for each answer before
 * asking again. Voice calls will need a push channel; polling is enough for a timer and a few buttons.
 *
 * @template T
 * @param {() => Promise<T>} load - Fetches the data. The latest version is always used.
 * @param {{ms?: number, enabled?: boolean}} [options] - ms: how often to load (default {@link POLL_MS});
 *   enabled: false pauses loading.
 * @returns {{data: T | null, setData: Function, error: string, refresh: () => Promise<T | null>}} The latest
 *   data (null until the first load), a way to replace it after an action, the latest error message
 *   ('' when fine), and a way to load at once.
 */
export function usePolling(load, { ms = POLL_MS, enabled = true } = {}) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const loadRef = useRef(load);

  useEffect(() => {
    loadRef.current = load;
  });

  /**
   * Loads once now.
   *
   * @returns {Promise<T | null>} The new data, or null if loading failed (the error is kept in `error`).
   */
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
    /**
     * Loads, then schedules the next load. Waiting for each answer first means slow replies don't pile up.
     *
     * @returns {Promise<void>} Resolves once this load is done and the next is scheduled.
     */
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

/**
 * How far the server's clock is ahead of this device's, from a response that carries the server's time.
 *
 * @param {{serverNow?: string} | null} view - An API response with `serverNow` (ISO time).
 * @returns {number} Milliseconds to add to Date.now() to get the server's time; 0 if unknown.
 */
export const clockOffset = (view) => (view?.serverNow ? Date.parse(view.serverNow) - Date.now() : 0);
