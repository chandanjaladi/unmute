import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { DEFAULT_DURATION, DEFAULT_LANGUAGE } from './options';

// The speaker's session as it moves through the flow:
//   Home (language, duration) -> Payment -> Speaker entry (optional name) -> Session (timer)
// Kept in sessionStorage so a refresh doesn't lose it, and so it's gone when the tab closes.

const STORAGE_KEY = 'unmute_session';

const EMPTY = {
  language: DEFAULT_LANGUAGE,
  duration: DEFAULT_DURATION, // minutes
  paid: false,
  displayName: '',
  startedAt: null, // epoch ms once the session starts
};

function load() {
  try {
    return { ...EMPTY, ...JSON.parse(sessionStorage.getItem(STORAGE_KEY) || '{}') };
  } catch {
    return EMPTY;
  }
}

const SessionContext = createContext(null);

export function SessionProvider({ children }) {
  const [session, setSession] = useState(load);

  const update = useCallback((changes) => {
    setSession((current) => {
      const next = { ...current, ...changes };
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(next));
      return next;
    });
  }, []);

  const value = useMemo(
    () => ({
      session,
      choose: (language, duration) =>
        update({ language, duration, paid: false, displayName: '', startedAt: null }),
      markPaid: () => update({ paid: true }),
      start: (displayName) => update({ displayName, startedAt: Date.now() }),
      end: () => {
        sessionStorage.removeItem(STORAGE_KEY);
        setSession(EMPTY);
      },
    }),
    [session, update],
  );

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const context = useContext(SessionContext);
  if (!context) throw new Error('useSession must be used inside <SessionProvider>');
  return context;
}
