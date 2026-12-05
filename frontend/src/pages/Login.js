import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

// role="listener" logs in through the listener endpoint, which refuses speaker accounts.
function Login({ role }) {
  const asListener = role === 'listener';
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await login(username.trim(), password, { asListener });
      const fallback = asListener ? '/account' : '/';
      navigate(location.state?.from || fallback, { replace: true });
    } catch (err) {
      setError(err.message);
      setSubmitting(false);
    }
  };

  return (
    <div className="card">
      <h2>{asListener ? 'Listener login' : 'Log in'}</h2>
      {location.state?.notice && <p className="notice">{location.state.notice}</p>}
      {error && <p className="error" role="alert">{error}</p>}
      <form onSubmit={handleSubmit}>
        <label>
          Username
          <input type="text" autoComplete="username" value={username}
                 onChange={(e) => setUsername(e.target.value)} required />
        </label>
        <label>
          Password
          <input type="password" autoComplete="current-password" value={password}
                 onChange={(e) => setPassword(e.target.value)} required />
        </label>
        <button type="submit" disabled={submitting}>
          {submitting ? 'Logging in…' : 'Log in'}
        </button>
      </form>
      <p className="muted">
        No account?{' '}
        <Link to={asListener ? '/listener-signup' : '/signup'}>Sign up</Link>
      </p>
    </div>
  );
}

export default Login;
