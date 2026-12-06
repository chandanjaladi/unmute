import { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { useSession } from '../session/SessionContext';

// Last step before a session: an optional name the listener will see. Leave it blank to stay anonymous.
function SpeakerEntry() {
  const { session, start } = useSession();
  const navigate = useNavigate();
  const [name, setName] = useState(session.displayName);

  // Reached without going through checkout: start from the beginning.
  if (!session.paid) return <Navigate to="/" replace />;

  const handleSubmit = (e) => {
    e.preventDefault();
    start(name.trim());
    navigate('/session');
  };

  return (
    <div className="card">
      <h1 className="page-title">Enter Session</h1>
      <p className="muted">
        {session.language} · {session.duration} mins
      </p>
      <form onSubmit={handleSubmit}>
        <label>
          Your name (optional)
          <input type="text" value={name} onChange={(e) => setName(e.target.value)} maxLength={40}
                 placeholder="Leave blank to stay anonymous" />
        </label>
        <button type="submit">Join Session</button>
      </form>
    </div>
  );
}

export default SpeakerEntry;
