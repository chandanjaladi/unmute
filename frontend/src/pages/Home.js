import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

function Home() {
  const { user, loading, logout } = useAuth();

  if (loading) return <p className="muted center">Loading…</p>;

  return (
    <div className="card">
      <h1>Unmute</h1>
      <p className="muted">A safe space to be heard. No identities, no judgments.</p>

      {user ? (
        <>
          <p>
            Signed in as <strong>{user.username}</strong> ({user.role})
          </p>
          <div className="actions">
            {user.role === 'listener' && <Link className="button" to="/account">Account settings</Link>}
            <button type="button" className="secondary" onClick={logout}>Log out</button>
          </div>
        </>
      ) : (
        <>
          <div className="actions">
            <Link className="button" to="/login">Log in</Link>
            <Link className="button secondary" to="/signup">Sign up</Link>
          </div>
          <p className="muted">
            Want to listen? <Link to="/listener-login">Listener login</Link> ·{' '}
            <Link to="/listener-signup">Become a listener</Link>
          </p>
        </>
      )}
    </div>
  );
}

export default Home;
