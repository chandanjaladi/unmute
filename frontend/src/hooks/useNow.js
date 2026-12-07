import { useEffect, useState } from 'react';

/**
 * The current time, updated every second, for countdowns.
 *
 * @param {number} [offset=0] - Milliseconds to add, usually how far the server's clock is ahead of this device's.
 * @returns {number} The current time in milliseconds since 1970, shifted by `offset`.
 */
export function useNow(offset = 0) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);
  return now + offset;
}
