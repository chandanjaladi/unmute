import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import AuthPoints from '../components/AuthPoints';
import RoleSwitch from '../components/RoleSwitch';
import SplitPage from '../components/SplitPage';

// role="listener" logs in through the listener endpoint, which only accepts companion accounts.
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
      navigate(location.state?.from || (asListener ? '/listen' : '/'), { replace: true });
    } catch (err) {
      setError(err.message);
      setSubmitting(false);
    }
  };

  return (
    <SplitPage
      aside={
        <>
          <header className="page-head page-head--start">
            <h1>Welcome back</h1>
            <p>{asListener ? 'Log in to listen.' : 'Log in to talk.'}</p>
          </header>
          <AuthPoints asListener={asListener} />
        </>
      }
    >
      <div className="card">
        <RoleSwitch mode="login" asListener={asListener} />
        <form className="stack" onSubmit={handleSubmit}>
          {location.state?.notice && <Alert tone="success">{location.state.notice}</Alert>}
          {error && <Alert tone="error">{error}</Alert>}
          <div className="field">
            <label className="field__label" htmlFor="username">Username</label>
            <input id="username" className="input" type="text" autoComplete="username" value={username}
                   onChange={(e) => setUsername(e.target.value)} required />
          </div>
          <div className="field">
            <label className="field__label" htmlFor="password">Password</label>
            <input id="password" className="input" type="password" autoComplete="current-password" value={password}
                   onChange={(e) => setPassword(e.target.value)} required />
          </div>
          <button type="submit" className="btn btn--primary btn--lg btn--block" disabled={submitting}>
            {submitting ? 'Logging in…' : 'Log in'}
          </button>
        </form>
      </div>

      <p className="link-row">
        New here? <Link to={asListener ? '/listener-signup' : '/signup'}>Create an account</Link>
      </p>
    </SplitPage>
  );
}

export default Login;
