import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { ArrowLeft, Phone } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import Stepper from '../components/Stepper';
import { useSession } from '../session/SessionContext';
import { NAME_PATTERN } from '../session/options';

const tidy = (name) => name.trim().replace(/\s+/g, ' ');

// Connecting you with a companion needs an account, so we know where to send them back.
function LoginGate() {
  return (
    <div className="card stack center">
      <p>
        Log in so we can connect you with a companion and keep the session in your history. Your companion
        still only sees the name you choose here.
      </p>
      <div className="btn-row">
        <Link to="/login" state={{ from: '/speaker-entry' }} className="btn btn--primary btn--lg">Log in</Link>
        <Link to="/signup" state={{ from: '/speaker-entry' }} className="btn btn--secondary btn--lg">
          Create an account
        </Link>
      </div>
    </div>
  );
}

// Step 3: join. An optional name for the companion: letters only; blank stays anonymous.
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

  return (
    <>
      <Link to="/payment" className="back-link"><ArrowLeft size={16} aria-hidden="true" /> Back</Link>
      <Stepper current={3} />
      <header className="page-head">
        <h1>What should we call you?</h1>
        <p>Optional. Leave it blank to stay anonymous.</p>
      </header>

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
    </>
  );
}

export default SpeakerEntry;
