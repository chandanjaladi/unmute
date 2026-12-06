import { useEffect, useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useSession } from '../session/SessionContext';

function formatTime(totalSeconds) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, '0')}`;
}

// The session screen. Audio calling isn't built yet, so for now this is the session timer.
// Time left is worked out from when the session started, so a refresh doesn't reset it.
function Session() {
  const { session, end } = useSession();
  const navigate = useNavigate();
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);

  if (!session.startedAt) return <Navigate to="/" replace />;

  const endsAt = session.startedAt + session.duration * 60 * 1000;
  const secondsLeft = Math.max(0, Math.ceil((endsAt - now) / 1000));
  const over = secondsLeft === 0;

  const handleEnd = () => {
    end();
    navigate('/');
  };

  return (
    <div className="card wide center">
      <h1 className="page-title">{over ? 'Session Ended' : 'Audio Session In Progress'}</h1>
      <div className="timer" role="timer" aria-live="off">{formatTime(secondsLeft)}</div>
      <p className="muted">
        {session.displayName ? `Joined as ${session.displayName}` : 'Joined anonymously'} · {session.language}
      </p>
      <p className="notice">
        Audio calling isn't connected yet. This screen shows the session timer, which ends the session
        when time is up.
      </p>
      {over ? (
        <div className="actions">
          <button type="button" onClick={handleEnd}>Back home</button>
        </div>
      ) : (
        <div className="actions">
          <button type="button" className="secondary" onClick={handleEnd}>End session</button>
        </div>
      )}
      <p className="muted">Need support right now? See <Link to="/help">Help</Link>.</p>
    </div>
  );
}

export default Session;
