import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';

// Guards a route: sends logged-out users to the right login page, and turns away
// users with the wrong role. The server checks too; this only keeps the UI honest.
export default function RequireAuth({ role, children }) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) return <p className="muted center">Loading…</p>;

  if (!user) {
    const loginPath = role === 'listener' ? '/listener-login' : '/login';
    return <Navigate to={loginPath} replace state={{ from: location.pathname }} />;
  }

  if (role && user.role !== role) {
    return (
      <div className="card">
        <h2>Listeners only</h2>
        <p className="muted">This page is for listener accounts.</p>
        <Link to="/">Back home</Link>
      </div>
    );
  }

  return children;
}
