import { useEffect, useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { PhoneOff } from 'lucide-react';
import Alert from '../components/Alert';
import { useSession } from '../session/SessionContext';

const RADIUS = 90;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

function formatTime(totalSeconds) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, '0')}`;
}

// The live session. Audio calling isn't built yet, so this is the session timer:
// a ring that empties as time passes, with a slow breathing glow behind it.
// Time left comes from when the session started, so a refresh doesn't reset it.
function Session() {
  const { session, end } = useSession();
  const navigate = useNavigate();
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);

  if (!session.startedAt) return <Navigate to="/" replace />;

  const total = session.duration * 60;
  const endsAt = session.startedAt + total * 1000;
  const secondsLeft = Math.max(0, Math.ceil((endsAt - now) / 1000));
  const over = secondsLeft === 0;

  const handleEnd = () => {
    end();
    navigate('/');
  };

  return (
    <div className="center">
      <header className="page-head">
        <h1>{over ? 'Session complete' : "You're in session"}</h1>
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

      {over ? (
        <button type="button" className="btn btn--primary btn--lg" onClick={handleEnd}>Back home</button>
      ) : (
        <button type="button" className="btn btn--secondary btn--lg" onClick={handleEnd}>
          <PhoneOff size={18} aria-hidden="true" />
          End session
        </button>
      )}

      <div className="session-note">
        <Alert>Voice calling is on its way. For now, this screen keeps time for your session.</Alert>
      </div>
    </div>
  );
}

export default Session;
