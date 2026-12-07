import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';

/**
 * Wraps a page that needs a login. Logged-out visitors go to the login page and come back here
 * afterwards. The server checks too; this only spares them a page that can't load.
 *
 * @param {object} props
 * @param {import('react').ReactNode} props.children - The page to show once logged in.
 * @returns {import('react').ReactNode} A loading note, a redirect to login, or the page.
 */
export default function RequireAuth({ children }) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) return <p className="muted center">Loading…</p>;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return children;
}
