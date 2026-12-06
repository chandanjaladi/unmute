import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { ArrowLeft, Phone } from 'lucide-react';
import Stepper from '../components/Stepper';
import { useSession } from '../session/SessionContext';

// Step 3: join. An optional name for the listener; blank stays anonymous.
function SpeakerEntry() {
  const { session, start } = useSession();
  const navigate = useNavigate();
  const [name, setName] = useState(session.displayName);

  // Reached without confirming: start from the beginning.
  if (!session.paid) return <Navigate to="/" replace />;

  const handleSubmit = (e) => {
    e.preventDefault();
    start(name.trim());
    navigate('/session');
  };

  return (
    <>
      <Link to="/payment" className="back-link"><ArrowLeft size={16} aria-hidden="true" /> Back</Link>
      <Stepper current={3} />
      <header className="page-head">
        <h1>What should we call you?</h1>
        <p>Optional. Leave it blank to stay anonymous.</p>
      </header>

      <form className="card stack" onSubmit={handleSubmit}>
        <div className="field">
          <label className="field__label" htmlFor="display-name">Your name</label>
          <input id="display-name" className="input" type="text" value={name} maxLength={40}
                 placeholder="Anonymous" autoComplete="off" onChange={(e) => setName(e.target.value)} />
        </div>
        <button type="submit" className="btn btn--primary btn--lg btn--block">
          <Phone size={18} aria-hidden="true" />
          Join session
        </button>
      </form>
    </>
  );
}

export default SpeakerEntry;
