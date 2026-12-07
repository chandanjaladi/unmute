import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api } from '../api/client';

/**
 * A logged-in account, as the API returns it. Never includes the password.
 *
 * @typedef {object} User
 * @property {number} id - The account id.
 * @property {string} name - Full name.
 * @property {string} email - Email address.
 * @property {string} username - Username.
 * @property {'speaker' | 'listener'} role - 'listener' for companions, 'speaker' for people who talk.
 * @property {boolean} guest - True for guest accounts (no email or password).
 * @property {boolean} admin - True for admins, who review reports and approve companions.
 * @property {'pending' | 'approved' | 'declined' | null} companionStatus - Companions only: their application.
 * @property {boolean} pledged - Companions only: whether they've taken the companion pledge.
 * @property {boolean} emailAlerts - Companions only: whether they're emailed when asked for while away.
 */

const AuthContext = createContext(null);

/**
 * Keeps track of who is logged in and offers the account actions to every page below it. The
 * server session is the source of truth: on load it asks /api/auth/me rather than trusting
 * anything kept in the browser.
 *
 * @param {object} props
 * @param {import('react').ReactNode} props.children - The app.
 * @returns {import('react').ReactNode} The app, with the auth context available.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    api
      .get('/api/auth/me')
      .then((me) => !cancelled && setUser(me))
      .catch(() => !cancelled && setUser(null))
      .finally(() => !cancelled && setLoading(false));
    return () => {
      cancelled = true;
    };
  }, []);

  /**
   * Logs in and remembers the account.
   *
   * @param {string} username - The username.
   * @param {string} password - The password.
   * @param {{asListener?: boolean}} [options] - asListener: log in through the companion-only endpoint.
   * @returns {Promise<User>} The logged-in account.
   */
  const login = useCallback(async (username, password, { asListener = false } = {}) => {
    const path = asListener ? '/api/auth/listener-login' : '/api/auth/login';
    const me = await api.post(path, { username, password });
    setUser(me);
    return me;
  }, []);

  /**
   * Creates an account. It doesn't log in; the person logs in next.
   *
   * @param {{name: string, email: string, username: string, password: string}} details - The new account.
   * @param {{asListener?: boolean}} [options] - asListener: create a companion account.
   * @returns {Promise<User>} The created account.
   */
  const signup = useCallback((details, { asListener = false } = {}) => {
    const path = asListener ? '/api/auth/listener-signup' : '/api/auth/signup';
    return api.post(path, details);
  }, []);

  /**
   * Logs out. The account is forgotten here even if the server can't be reached.
   *
   * @returns {Promise<void>} Resolves once done.
   */
  const logout = useCallback(async () => {
    try {
      await api.post('/api/auth/logout');
    } finally {
      setUser(null);
    }
  }, []);

  /**
   * Changes your own name and email.
   *
   * @param {{name: string, email: string}} profile - The new name and email.
   * @returns {Promise<User>} The updated account.
   */
  const updateProfile = useCallback(async (profile) => {
    const me = await api.put('/api/auth/me', profile);
    setUser(me);
    return me;
  }, []);

  /**
   * Changes your own password.
   *
   * @param {string} currentPassword - The password you have now.
   * @param {string} newPassword - The new password, 8 to 72 characters.
   * @returns {Promise<null>} Resolves once changed.
   */
  const changePassword = useCallback(
    (currentPassword, newPassword) => api.put('/api/auth/password', { currentPassword, newPassword }),
    [],
  );

  /**
   * Continues without an account: the server makes a guest account and logs it in.
   *
   * @returns {Promise<User>} The guest account.
   */
  const continueAsGuest = useCallback(async () => {
    const me = await api.post('/api/auth/guest', { acceptTerms: true });
    setUser(me);
    return me;
  }, []);

  /**
   * Reloads the logged-in account, after something about it changed on the server (such as taking
   * the companion pledge).
   *
   * @returns {Promise<User | null>} The account, or null if no longer logged in.
   */
  const refresh = useCallback(async () => {
    try {
      const me = await api.get('/api/auth/me');
      setUser(me);
      return me;
    } catch {
      setUser(null);
      return null;
    }
  }, []);

  /** What pages get from {@link useAuth}; rebuilt only when something in it changes. */
  const value = useMemo(
    () => ({ user, loading, login, signup, logout, updateProfile, changePassword, continueAsGuest, refresh }),
    [user, loading, login, signup, logout, updateProfile, changePassword, continueAsGuest, refresh],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

/**
 * Who is logged in, and the account actions.
 *
 * @returns {{user: User | null, loading: boolean, login: Function, signup: Function, logout: Function,
 *   updateProfile: Function, changePassword: Function, continueAsGuest: Function, refresh: Function}} The auth
 *   state and actions. `loading` is true until
 *   the first check of who is logged in has finished.
 * @throws {Error} If used outside an AuthProvider.
 */
export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>');
  return context;
}
