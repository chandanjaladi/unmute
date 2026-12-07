import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { ArrowRight, Clock, HeartHandshake, ShieldCheck, X } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import LanguagePicker from '../components/LanguagePicker';
import { useSession } from '../session/SessionContext';
import { DURATIONS, FREE_PERCENT } from '../session/options';

const MIN = DURATIONS[0];
const MAX = DURATIONS[DURATIONS.length - 1];
const STEP = DURATIONS[1] - DURATIONS[0];

const PROMISES = [
  { Icon: ShieldCheck, title: 'Stay anonymous', text: 'Share a name only if you want to.' },
  { Icon: HeartHandshake, title: 'Change your mind', text: `Talk for less than ${FREE_PERCENT}% of your time and pay nothing.` },
  { Icon: Clock, title: 'Your pace', text: 'Talk 5 to 60 minutes, and add more time whenever you need it.' },
];

/**
 * Step 1, Choose: the language and how long to talk, beside a few reassuring points. Companions are
 * sent to their Listen page instead.
 *
 * @returns {import('react').ReactElement} The home page.
 */
function Home() {
  const { user } = useAuth();
  const { session, choose, askFor } = useSession();
  const navigate = useNavigate();
  const [language, setLanguage] = useState(session.language);
  const [duration, setDuration] = useState(session.duration);

  /**
   * Saves the choice and goes on to Confirm.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   */
  const handleSubmit = (e) => {
    e.preventDefault();
    choose(language, duration);
    navigate('/payment');
  };

  // Companions have their own home: the Listen page.
  if (user?.role === 'listener') return <Navigate to="/listen" replace />;

  const fill = `${((duration - MIN) / (MAX - MIN)) * 100}%`;

  return (
    <div className="wide split">
      <div className="split__intro">
        <header className="page-head page-head--start">
          <span className="eyebrow">Anonymous · Voice · Kind</span>
          <h1>Say it out loud.</h1>
          <p>Talk to a caring companion for as long as you need. No names, no judgement.</p>
        </header>

        <ul className="promises">
          {PROMISES.map(({ Icon, title, text }) => (
            <li key={title}>
              <span className="promises__icon"><Icon size={20} aria-hidden="true" /></span>
              <span>
                <strong>{title}</strong>
                {text}
              </span>
            </li>
          ))}
        </ul>
      </div>

      <div className="split__main">
        <form className="card stack" onSubmit={handleSubmit}>
          {session.companion && (
            <div className="again" role="status">
              <span className="avatar" aria-hidden="true">{session.companion.name.charAt(0)}</span>
              <span className="again__text">
                <strong>Talking with {session.companion.name} again</strong>
                We'll ask {session.companion.name} first.
              </span>
              <button type="button" className="icon-btn" aria-label={`Don't ask for ${session.companion.name}`}
                      onClick={() => askFor(null)}>
                <X size={18} aria-hidden="true" />
              </button>
            </div>
          )}
          <fieldset className="field fieldset">
            <legend className="field__label legend">Language</legend>
            <LanguagePicker value={language} onChange={setLanguage} />
          </fieldset>

          <div className="field">
            <label className="field__label" htmlFor="duration">
              How long?
              <span className="field__value" aria-hidden="true">{duration} min</span>
            </label>
            <input id="duration" className="range" type="range" min={MIN} max={MAX} step={STEP} value={duration}
                   style={{ '--fill': fill }} aria-valuetext={`${duration} minutes`}
                   onChange={(e) => setDuration(Number(e.target.value))} />
            <div className="range__scale" aria-hidden="true">
              <span>{MIN} min</span>
              <span>{MAX} min</span>
            </div>
          </div>

          <button type="submit" className="btn btn--primary btn--lg btn--block">
            Continue
            <ArrowRight size={18} aria-hidden="true" />
          </button>
        </form>

        <p className="link-row">
          Here to listen instead? <Link to="/listener-signup">Become a companion</Link>
        </p>
      </div>
    </div>
  );
}

export default Home;
