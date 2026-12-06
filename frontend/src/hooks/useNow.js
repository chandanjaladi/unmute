import { useEffect, useState } from 'react';

/** The current time in ms, updated every second, shifted by `offset` (the server's clock lead). */
export function useNow(offset = 0) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);
  return now + offset;
}
