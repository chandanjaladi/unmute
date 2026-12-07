import { useState } from 'react';
import { Link } from 'react-router-dom';
import { KeyRound, MailCheck } from 'lucide-react';
import { api } from '../api/client';
import Alert from '../components/Alert';
import SplitPage from '../components/SplitPage';

/**
 * "Forgot password?": asks for an email address and sends a reset link. The answer is the same whether
 * or not the address has an account, so nobody can use this to find out who does.
 *
 * @returns {import('react').ReactElement} The page.
 */
function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  /**
   * Asks for the link.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await api.post('/api/auth/forgot-password', { email: email.trim() });
      setSent(true);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <SplitPage
      aside={
        <header className="page-head page-head--start">
          <span className="empty__icon"><KeyRound size={30} aria-hidden="true" /></span>
          <h1>Forgot your password?</h1>
          <p>Enter the email you signed up with and we'll send you a link to choose a new one.</p>
        </header>
      }
    >
      {sent ? (
        <div className="card stack center" role="status">
          <span className="empty__icon"><MailCheck size={30} aria-hidden="true" /></span>
          <h2 className="title-md">Check your email</h2>
          <p>
            If an account uses <strong>{email.trim()}</strong>, a link to reset the password is on its way. It works
            for one hour.
          </p>
          <Link to="/login" className="btn btn--secondary">Back to log in</Link>
        </div>
      ) : (
        <form className="card stack" onSubmit={handleSubmit}>
          {error && <Alert tone="error">{error}</Alert>}
          <div className="field">
            <label className="field__label" htmlFor="email">Email</label>
            <input id="email" className="input" type="email" autoComplete="email" value={email} required
                   onChange={(e) => setEmail(e.target.value)} />
          </div>
          <button type="submit" className="btn btn--primary btn--lg btn--block" disabled={busy}>
            {busy ? 'Sending…' : 'Send reset link'}
          </button>
          <p className="center"><Link to="/login">Back to log in</Link></p>
        </form>
      )}
    </SplitPage>
  );
}

export default ForgotPassword;
