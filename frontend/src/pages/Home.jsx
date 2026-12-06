import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, Clock, HeartHandshake, ShieldCheck } from 'lucide-react';
import LanguagePicker from '../components/LanguagePicker';
import { useSession } from '../session/SessionContext';
import { DURATIONS, FREE_MINUTES } from '../session/options';

const MIN = DURATIONS[0];
const MAX = DURATIONS[DURATIONS.length - 1];
const STEP = DURATIONS[1] - DURATIONS[0];

const PROMISES = [
  { Icon: ShieldCheck, title: 'Stay anonymous', text: 'Share a name only if you want to.' },
  { Icon: HeartHandshake, title: 'Change your mind', text: `End in the first ${FREE_MINUTES} minutes and pay nothing.` },
  { Icon: Clock, title: 'Your pace', text: 'Talk 5 to 60 minutes, and add more time whenever you need it.' },
];

function Home() {
  const { session, choose } = useSession();
  const navigate = useNavigate();
  const [language, setLanguage] = useState(session.language);
  const [duration, setDuration] = useState(session.duration);

  const handleSubmit = (e) => {
    e.preventDefault();
    choose(language, duration);
    navigate('/payment');
  };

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
