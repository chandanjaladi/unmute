import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { api } from '../api/client';
import { defaultLanguage } from '../locale/languages';
import { DEFAULT_DURATION, findLanguage } from './options';

// The booking as it moves through the flow:
//   Home (language, duration) -> Payment -> Join (optional name) -> Session
// Kept in sessionStorage so a refresh doesn't lose it. Once booked, the server holds the
// session itself (waiting, live, ended); `recordId` points at it.

const STORAGE_KEY = 'unmute_session';
const LANGUAGE_KEY = 'unmute_language'; // remembered across visits

function lastLanguage() {
  try {
    const saved = localStorage.getItem(LANGUAGE_KEY);
    return findLanguage(saved) ? saved : defaultLanguage();
  } catch {
    return defaultLanguage();
  }
}

const empty = () => ({
  language: lastLanguage(),
  duration: DEFAULT_DURATION, // minutes
  companion: null, // { id, name } when asking for someone you've talked with before
  paid: false,
  displayName: '',
  recordId: null, // the server's session id once booked
});

function load() {
  try {
    return { ...empty(), ...JSON.parse(sessionStorage.getItem(STORAGE_KEY) || '{}') };
  } catch {
    return empty();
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

  const choose = useCallback(
    (language, duration) => {
      try {
        localStorage.setItem(LANGUAGE_KEY, language);
      } catch {
        // Private mode: just don't remember it.
      }
      update({ language, duration, paid: false, recordId: null });
    },
    [update],
  );

  // "Talk to them again": the next booking asks for this companion. null clears it.
  const askFor = useCallback((companion) => update({ companion }), [update]);

  const start = useCallback(
    async (displayName) => {
      const record = await api.post('/api/sessions', {
        language: session.language,
        minutes: session.duration,
        displayName,
        companionId: session.companion?.id ?? null,
      });
      update({ displayName, recordId: record.id });
      return record;
    },
    [session.language, session.duration, session.companion, update],
  );

  const finish = useCallback(() => {
    sessionStorage.removeItem(STORAGE_KEY);
    setSession(empty());
  }, []);

  const value = useMemo(
    () => ({ session, choose, askFor, markPaid: () => update({ paid: true }), start, finish }),
    [session, choose, askFor, update, start, finish],
  );

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const context = useContext(SessionContext);
  if (!context) throw new Error('useSession must be used inside <SessionProvider>');
  return context;
}
