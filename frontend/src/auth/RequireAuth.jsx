import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';

// Sends logged-out users to log in, then back here afterwards. The server checks too.
export default function RequireAuth({ children }) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) return <p className="muted center">Loading…</p>;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return children;
}
