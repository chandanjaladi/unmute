import { useEffect, useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { CircleCheck, PhoneOff, Plus } from 'lucide-react';
import Alert from '../components/Alert';
import { useAuth } from '../auth/AuthContext';
import { useSession } from '../session/SessionContext';
import { EXTENSIONS, FREE_MINUTES, MAX_TOTAL_MINUTES, extensionPrice, formatPrice } from '../session/options';

const RADIUS = 90;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

function formatTime(totalSeconds) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, '0')}`;
}

// After the session: how long it ran and what it cost.
function Summary({ done }) {
  const { user } = useAuth();
  const { session } = useSession();
  const { summary } = session;

  return (
    <div className="center">
      <span className="summary-icon"><CircleCheck size={32} aria-hidden="true" /></span>
      <header className="page-head">
        <h1>Thank you for talking</h1>
        <p>It takes courage to say things out loud.</p>
      </header>

      <div className="card stack">
        <div className="summary">
          <div className="summary__row"><span>Language</span><strong>{session.language}</strong></div>
          <div className="summary__row"><span>Talked for</span><strong>{summary.minutes < 1 ? 'Under a minute' : `${summary.minutes} min`}</strong></div>
          <div className="summary__row summary__row--total">
            <span>Charged</span>
            <strong>{summary.refunded ? formatPrice(0) : formatPrice(summary.amount)}</strong>
          </div>
        </div>
        {summary.refunded && (
          <Alert tone="success">
            You ended within the first {FREE_MINUTES} minutes, so this one is free.
          </Alert>
        )}
        <div className="btn-row">
          <button type="button" className="btn btn--primary btn--lg" onClick={() => done('/')}>Back home</button>
          {user && summary.saved && (
            <button type="button" className="btn btn--secondary btn--lg" onClick={() => done('/history')}>
              See history
            </button>
          )}
        </div>
        {!user && (
          <p className="muted">
            Sessions are saved to your history when you're <Link to="/signup" onClick={(e) => { e.preventDefault(); done('/signup'); }}>signed up</Link>.
          </p>
        )}
      </div>
    </div>
  );
}

// The live session. Audio calling isn't built yet, so this is the session timer:
// a ring that empties as time passes, with a slow breathing glow behind it.
// Time left comes from when the session started, so a refresh doesn't reset it.
function Session() {
  const { session, extend, end, finish } = useSession();
  const navigate = useNavigate();
  const [leaving, setLeaving] = useState(false);
  const [now, setNow] = useState(() => Date.now());
  const [confirming, setConfirming] = useState(false);
  const [adding, setAdding] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);

  // Navigation is a transition, so the cleared session renders first: show nothing meanwhile
  // instead of bouncing home.
  if (leaving) return null;
  if (session.summary) {
    return (
      <Summary
        done={(to) => {
          setLeaving(true);
          finish();
          navigate(to);
        }}
      />
    );
  }
  if (!session.startedAt) return <Navigate to="/" replace />;

  const total = session.duration * 60;
  const endsAt = session.startedAt + total * 1000;
  const secondsLeft = Math.max(0, Math.ceil((endsAt - now) / 1000));
  const over = secondsLeft === 0;
  const freeSecondsLeft = Math.max(0, Math.ceil((session.startedAt + FREE_MINUTES * 60_000 - now) / 1000));
  const extensions = EXTENSIONS.filter((m) => session.duration + m <= MAX_TOTAL_MINUTES);

  const run = async (action) => {
    setError('');
    setBusy(true);
    try {
      await action();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const handleExtend = (minutes) =>
    run(async () => {
      await extend(minutes);
      setAdding(false);
    });

  return (
    <div className="center">
      <header className="page-head">
        <h1>{over ? 'Time is up' : "You're in session"}</h1>
        <p>
          {session.displayName ? `As ${session.displayName}` : 'Anonymous'} · {session.language}
        </p>
      </header>

      <div className={`ring${over ? '' : ' ring--live'}`}>
        <svg viewBox="0 0 200 200" aria-hidden="true">
          <circle className="ring__track" cx="100" cy="100" r={RADIUS} />
          <circle className="ring__progress" cx="100" cy="100" r={RADIUS}
                  strokeDasharray={CIRCUMFERENCE}
                  strokeDashoffset={CIRCUMFERENCE * (1 - secondsLeft / total)} />
        </svg>
        <div className="ring__center">
          <span className="ring__time" role="timer" aria-live="off">{formatTime(secondsLeft)}</span>
          <span className="ring__label">{over ? 'Time is up' : 'remaining'}</span>
        </div>
      </div>

      {error && <div className="session-note"><Alert tone="error">{error}</Alert></div>}

      {over ? (
        <button type="button" className="btn btn--primary btn--lg" disabled={busy} onClick={() => run(end)}>
          Finish
        </button>
      ) : confirming ? (
        <div className="confirm" role="group" aria-label="End the session?">
          <p>
            End the session now?
            {freeSecondsLeft > 0 && ' You won’t be charged.'}
          </p>
          <div className="btn-row">
            <button type="button" className="btn btn--secondary" onClick={() => setConfirming(false)}>
              Keep talking
            </button>
            <button type="button" className="btn btn--danger" disabled={busy} onClick={() => run(end)}>
              <PhoneOff size={18} aria-hidden="true" />
              End now
            </button>
          </div>
        </div>
      ) : (
        <>
          <div className="btn-row">
            {extensions.length > 0 && (
              <button type="button" className="btn btn--secondary btn--lg" aria-expanded={adding}
                      onClick={() => setAdding((a) => !a)}>
                <Plus size={18} aria-hidden="true" />
                Add time
              </button>
            )}
            <button type="button" className="btn btn--quiet btn--lg" onClick={() => setConfirming(true)}>
              <PhoneOff size={18} aria-hidden="true" />
              End session
            </button>
          </div>

          {adding && (
            <div className="extend" role="group" aria-label="Add time">
              {extensions.map((m) => (
                <button key={m} type="button" className="extend__option" disabled={busy}
                        onClick={() => handleExtend(m)}>
                  <strong>+{m} min</strong>
                  <span>{formatPrice(extensionPrice(m))}</span>
                </button>
              ))}
            </div>
          )}

          {freeSecondsLeft > 0 && (
            <p className="free-window">
              Not the right fit? End in the next <strong>{formatTime(freeSecondsLeft)}</strong> and pay nothing.
            </p>
          )}
        </>
      )}

      <div className="session-note">
        <Alert>Voice calling is on its way. For now, this screen keeps time for your session.</Alert>
      </div>
    </div>
  );
}

export default Session;
