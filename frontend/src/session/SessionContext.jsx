import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { DEFAULT_DURATION, DEFAULT_LANGUAGE, FREE_MINUTES, extensionPrice, findLanguage, sessionPrice } from './options';

// The session as it moves through the flow:
//   Home (language, duration) -> Payment -> Join (optional name) -> Session (timer) -> Summary
// Kept in sessionStorage so a refresh doesn't lose it, and so it's gone when the tab closes.
// When you're logged in, the session is also recorded on the server, which is what History lists.

const STORAGE_KEY = 'unmute_session';
const LANGUAGE_KEY = 'unmute_language'; // remembered across visits

function lastLanguage() {
  try {
    const saved = localStorage.getItem(LANGUAGE_KEY);
    return findLanguage(saved) ? saved : DEFAULT_LANGUAGE;
  } catch {
    return DEFAULT_LANGUAGE;
  }
}

const empty = () => ({
  language: lastLanguage(),
  duration: DEFAULT_DURATION, // minutes, including time added later
  paid: false,
  displayName: '',
  startedAt: null, // epoch ms once the session starts
  recordId: null, // server id when logged in
  amount: 0, // dollars
  summary: null, // set when the session ends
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
  const { user } = useAuth();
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
      update({ ...empty(), language, duration });
    },
    [update],
  );

  const start = useCallback(
    async (displayName) => {
      let record = null;
      if (user) {
        record = await api.post('/api/sessions', {
          language: session.language,
          minutes: session.duration,
          displayName,
        });
      }
      update({
        displayName,
        startedAt: record ? Date.parse(record.startedAt) : Date.now(),
        recordId: record?.id ?? null,
        amount: record ? record.amountCents / 100 : sessionPrice(session.duration),
      });
    },
    [user, session.language, session.duration, update],
  );

  const extend = useCallback(
    async (minutes) => {
      if (session.recordId) {
        const record = await api.post(`/api/sessions/${session.recordId}/extend`, { minutes });
        update({ duration: record.minutes, amount: record.amountCents / 100 });
      } else {
        update({ duration: session.duration + minutes, amount: session.amount + extensionPrice(minutes) });
      }
    },
    [session.recordId, session.duration, session.amount, update],
  );

  const end = useCallback(async () => {
    const endedAt = Math.min(Date.now(), session.startedAt + session.duration * 60_000);
    let summary = {
      minutes: Math.max(0, Math.round((endedAt - session.startedAt) / 60_000)),
      refunded: endedAt - session.startedAt < FREE_MINUTES * 60_000,
      amount: session.amount,
      saved: false,
    };
    if (session.recordId) {
      try {
        const record = await api.post(`/api/sessions/${session.recordId}/end`);
        summary = {
          minutes: Math.max(0, Math.round((Date.parse(record.endedAt) - Date.parse(record.startedAt)) / 60_000)),
          refunded: record.refunded,
          amount: record.amountCents / 100,
          saved: true,
        };
      } catch {
        // The summary still shows; the server will treat the session as over once its time is up.
      }
    }
    update({ summary });
  }, [session.startedAt, session.duration, session.amount, session.recordId, update]);

  const finish = useCallback(() => {
    sessionStorage.removeItem(STORAGE_KEY);
    setSession(empty());
  }, []);

  const value = useMemo(
    () => ({ session, choose, markPaid: () => update({ paid: true }), start, extend, end, finish }),
    [session, choose, update, start, extend, end, finish],
  );

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const context = useContext(SessionContext);
  if (!context) throw new Error('useSession must be used inside <SessionProvider>');
  return context;
}
