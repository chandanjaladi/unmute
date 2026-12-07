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

/**
 * @typedef {object} Booking
 * @property {string} language - The chosen language.
 * @property {number} duration - Minutes to book.
 * @property {{id: number, name: string} | null} companion - A companion to ask for by name, or null for anyone.
 * @property {boolean} paid - Whether the person got past the Confirm step.
 * @property {string} displayName - The name to share; '' for anonymous.
 * @property {number | null} recordId - The server's session id once booked.
 */

/**
 * The language to start with: the last one chosen on this device, or the person's likely language.
 *
 * @returns {string} A language name from LANGUAGES.
 */
function lastLanguage() {
  try {
    const saved = localStorage.getItem(LANGUAGE_KEY);
    return findLanguage(saved) ? saved : defaultLanguage();
  } catch {
    return defaultLanguage();
  }
}

/**
 * A fresh booking with nothing chosen yet.
 *
 * @returns {Booking} The empty booking.
 */
const empty = () => ({
  language: lastLanguage(),
  duration: DEFAULT_DURATION, // minutes
  companion: null, // { id, name } when asking for someone you've talked with before
  paid: false,
  displayName: '',
  recordId: null, // the server's session id once booked
});

/**
 * The booking saved in this tab, or a fresh one if there's none or it can't be read.
 *
 * @returns {Booking} The booking.
 */
function load() {
  try {
    return { ...empty(), ...JSON.parse(sessionStorage.getItem(STORAGE_KEY) || '{}') };
  } catch {
    return empty();
  }
}

const SessionContext = createContext(null);

/**
 * Holds the booking as someone moves through Home, Confirm and Join, and offers the actions
 * that change it.
 *
 * @param {object} props
 * @param {import('react').ReactNode} props.children - The app.
 * @returns {import('react').ReactNode} The app, with the session context available.
 */
export function SessionProvider({ children }) {
  const [session, setSession] = useState(load);

  /**
   * Changes part of the booking and saves it in this tab.
   *
   * @param {Partial<Booking>} changes - The fields to change.
   */
  const update = useCallback((changes) => {
    setSession((current) => {
      const next = { ...current, ...changes };
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(next));
      return next;
    });
  }, []);

  /**
   * Picks the language and length (Home's Continue), and remembers the language on this device.
   *
   * @param {string} language - The language.
   * @param {number} duration - Minutes to book.
   */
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

  /**
   * "Talk to them again": the next booking asks for this companion first.
   *
   * @param {{id: number, name: string} | null} companion - The companion, or null to ask for anyone.
   */
  const askFor = useCallback((companion) => update({ companion }), [update]);

  /**
   * Books the session on the server (Join session). It then waits for a companion.
   *
   * @param {string} displayName - The name to share; '' for anonymous.
   * @returns {Promise<import('./live').SessionView>} The new session, waiting.
   */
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

  /** Forgets the booking, after a session is over. */
  const finish = useCallback(() => {
    sessionStorage.removeItem(STORAGE_KEY);
    setSession(empty());
  }, []);

  /** What pages get from {@link useSession}; rebuilt only when something in it changes. */
  const value = useMemo(
    () => ({ session, choose, askFor, markPaid: () => update({ paid: true }), start, finish }),
    [session, choose, askFor, update, start, finish],
  );

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

/**
 * The current booking and the actions that change it.
 *
 * @returns {{session: Booking, choose: Function, askFor: Function, markPaid: Function, start: Function,
 *   finish: Function}} The booking and its actions. `markPaid()` records that Confirm was pressed.
 * @throws {Error} If used outside a SessionProvider.
 */
export function useSession() {
  const context = useContext(SessionContext);
  if (!context) throw new Error('useSession must be used inside <SessionProvider>');
  return context;
}
