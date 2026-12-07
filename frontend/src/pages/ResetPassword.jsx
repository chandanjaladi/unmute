import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { KeyRound } from 'lucide-react';
import { api } from '../api/client';
import Alert from '../components/Alert';
import SplitPage from '../components/SplitPage';

/**
 * The page a reset link opens: choose a new password (twice). The token comes from the link.
 *
 * @returns {import('react').ReactElement} The page.
 */
function ResetPassword() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
  const navigate = useNavigate();
  const [next, setNext] = useState('');
  const [repeat, setRepeat] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  /**
   * Checks the two passwords match, sets the new one, and goes to login.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();
    if (next !== repeat) {
      setError("The passwords don't match.");
      return;
    }
    setError('');
    setBusy(true);
    try {
      await api.post('/api/auth/reset-password', { token, newPassword: next });
      navigate('/login', { replace: true, state: { notice: 'Password changed. You can log in now.' } });
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  };

  return (
    <SplitPage
      aside={
        <header className="page-head page-head--start">
          <span className="empty__icon"><KeyRound size={30} aria-hidden="true" /></span>
          <h1>Choose a new password</h1>
          <p>At least 8 characters. After this, the link stops working.</p>
        </header>
      }
    >
      {!token ? (
        <div className="card stack center">
          <Alert tone="error">This reset link is incomplete.</Alert>
          <Link to="/forgot-password" className="btn btn--primary">Ask for a new link</Link>
        </div>
      ) : (
        <form className="card stack" onSubmit={handleSubmit}>
          {error && (
            <Alert tone="error">
              {error} {error.includes('link') && <Link to="/forgot-password">Ask for a new link</Link>}
            </Alert>
          )}
          <div className="field">
            <label className="field__label" htmlFor="new-password">New password</label>
            <input id="new-password" className="input" type="password" autoComplete="new-password" value={next}
                   minLength={8} maxLength={72} required onChange={(e) => setNext(e.target.value)} />
          </div>
          <div className="field">
            <label className="field__label" htmlFor="repeat-password">Confirm new password</label>
            <input id="repeat-password" className="input" type="password" autoComplete="new-password" value={repeat}
                   minLength={8} maxLength={72} required onChange={(e) => setRepeat(e.target.value)} />
          </div>
          <button type="submit" className="btn btn--primary btn--lg btn--block" disabled={busy}>
            {busy ? 'Saving…' : 'Save new password'}
          </button>
        </form>
      )}
    </SplitPage>
  );
}

export default ResetPassword;
