import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api } from '../api/client';

const AuthContext = createContext(null);

// The server session is the source of truth for who is logged in: on load we ask
// /api/auth/me rather than trusting anything kept in localStorage.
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

  const login = useCallback(async (username, password, { asListener = false } = {}) => {
    const path = asListener ? '/api/auth/listener-login' : '/api/auth/login';
    const me = await api.post(path, { username, password });
    setUser(me);
    return me;
  }, []);

  const signup = useCallback((details, { asListener = false } = {}) => {
    const path = asListener ? '/api/auth/listener-signup' : '/api/auth/signup';
    return api.post(path, details);
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.post('/api/auth/logout');
    } finally {
      setUser(null);
    }
  }, []);

  const updateProfile = useCallback(async (profile) => {
    const me = await api.put('/api/auth/me', profile);
    setUser(me);
    return me;
  }, []);

  const changePassword = useCallback(
    (currentPassword, newPassword) => api.put('/api/auth/password', { currentPassword, newPassword }),
    [],
  );

  const value = useMemo(
    () => ({ user, loading, login, signup, logout, updateProfile, changePassword }),
    [user, loading, login, signup, logout, updateProfile, changePassword],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>');
  return context;
}
