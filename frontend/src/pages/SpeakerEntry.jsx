import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { ArrowLeft, EyeOff, Phone, Type, UserRound } from 'lucide-react';
import SplitPage, { Points } from '../components/SplitPage';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import Stepper from '../components/Stepper';
import { useSession } from '../session/SessionContext';
import { NAME_PATTERN } from '../session/options';

/**
 * Tidies a typed name: trims it and squeezes repeated spaces to one.
 *
 * @param {string} name - The name as typed.
 * @returns {string} The tidied name; '' if it was only spaces.
 */
const tidy = (name) => name.trim().replace(/\s+/g, ' ');

/**
 * Shown on Join to people who aren't logged in: log in (to keep a history), continue as a guest
 * (agreeing to the terms), or create an account.
 *
 * @returns {import('react').ReactElement} The choices.
 */
function LoginGate() {
  const { continueAsGuest } = useAuth();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  /**
   * Continues as a guest; this page then shows the name form.
   *
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const asGuest = async () => {
    setError('');
    setBusy(true);
    try {
      await continueAsGuest();
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  };

  return (
    <div className="card stack center">
      {error && <Alert tone="error">{error}</Alert>}
      <p>
        Log in to keep this session in your history, or continue as a guest. Either way, your companion only sees
        the name you choose here.
      </p>
      <div className="btn-row">
        <Link to="/login" state={{ from: '/speaker-entry' }} className="btn btn--primary btn--lg">Log in</Link>
        <button type="button" className="btn btn--secondary btn--lg" disabled={busy} onClick={asGuest}>
          {busy ? 'One moment…' : 'Continue as a guest'}
        </button>
      </div>
      <p className="muted">
        By continuing as a guest, you confirm you're 18 or older and agree to the{' '}
        <Link to="/terms" target="_blank">Terms</Link> and the <Link to="/privacy" target="_blank">Privacy policy</Link>.
        No account? <Link to="/signup" state={{ from: '/speaker-entry' }}>Create one</Link>.
      </p>
    </div>
  );
}

/**
 * Step 3, Join: an optional name to share with the companion (letters only; blank stays anonymous),
 * then booking the session. Sends people who skipped ahead back to the start.
 *
 * @returns {import('react').ReactElement} The join page, the login gate, or a redirect.
 */
function SpeakerEntry() {
  const { user, loading } = useAuth();
  const { session, start } = useSession();
  const navigate = useNavigate();
  const [name, setName] = useState(session.displayName);
  const [touched, setTouched] = useState(false);
  const [error, setError] = useState('');
  const [joining, setJoining] = useState(false);

  // Reached without confirming: start from the beginning.
  if (!session.paid) return <Navigate to="/" replace />;
  // Already booked: the session screen follows it.
  if (session.recordId) return <Navigate to="/session" replace />;

  const cleaned = tidy(name);
  const nameError = cleaned && !NAME_PATTERN.test(cleaned) ? 'Use letters only, like “Asha” or “Ravi Kumar”.' : '';
  const showNameError = touched && nameError;

  /**
   * Checks the name, books the session and goes to the session screen. Shows the server's message if
   * booking fails.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once booked or failed.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();
    setTouched(true);
    if (nameError) return;
    setError('');
    setJoining(true);
    try {
      await start(cleaned);
      navigate('/session');
    } catch (err) {
      setError(err.message);
      setJoining(false);
    }
  };

  const aside = (
    <>
      <Link to="/payment" className="back-link"><ArrowLeft size={16} aria-hidden="true" /> Back</Link>
      <Stepper current={3} />
      <header className="page-head page-head--start">
        <h1>What should we call you?</h1>
        <p>Optional. Leave it blank to stay anonymous.</p>
      </header>
      <Points items={[
        { Icon: UserRound, title: 'Only this name is shared', text: 'Your companion never sees your account or email.' },
        { Icon: Type, title: 'Letters only', text: 'Any alphabet works: Asha, आशा, ఆశ.' },
        { Icon: EyeOff, title: 'Or stay anonymous', text: 'Leave it blank and you’ll appear as Anonymous.' },
      ]} />
    </>
  );

  return (
    <SplitPage aside={aside}>
      {loading ? null : !user ? (
        <LoginGate />
      ) : (
        <form className="card stack" onSubmit={handleSubmit} noValidate>
          {error && <Alert tone="error">{error}</Alert>}
          <div className="field">
            <label className="field__label" htmlFor="display-name">Your name</label>
            <input id="display-name" className="input" type="text" value={name} maxLength={40}
                   placeholder="Anonymous" autoComplete="off" aria-invalid={Boolean(showNameError)}
                   aria-describedby="display-name-hint"
                   onChange={(e) => {
                     setName(e.target.value);
                     setTouched(true);
                   }} />
            <span className={`field__hint${showNameError ? ' field__hint--error' : ''}`} id="display-name-hint">
              {showNameError || 'Letters only. No numbers or symbols.'}
            </span>
          </div>
          <button type="submit" className="btn btn--primary btn--lg btn--block" disabled={joining}>
            <Phone size={18} aria-hidden="true" />
            {joining ? 'Joining…' : 'Join session'}
          </button>
        </form>
      )}
    </SplitPage>
  );
}

export default SpeakerEntry;
