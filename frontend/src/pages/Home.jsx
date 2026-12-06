import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight } from 'lucide-react';
import { useSession } from '../session/SessionContext';
import { DURATIONS, LANGUAGES } from '../session/options';

const MIN = DURATIONS[0];
const MAX = DURATIONS[DURATIONS.length - 1];
const STEP = DURATIONS[1] - DURATIONS[0];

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
    <>
      <header className="page-head">
        <span className="eyebrow">Anonymous · Voice · Kind</span>
        <h1>Say it out loud.</h1>
        <p>Talk to a caring listener for as long as you need. No names, no judgement.</p>
      </header>

      <form className="card stack" onSubmit={handleSubmit}>
        <fieldset className="field fieldset">
          <legend className="field__label legend">Language</legend>
          <div className="chips" role="radiogroup" aria-label="Language">
            {LANGUAGES.map((l) => (
              <button key={l} type="button" role="radio" aria-checked={language === l} className="chip"
                      onClick={() => setLanguage(l)}>
                {l}
              </button>
            ))}
          </div>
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
        Here to listen instead? <Link to="/listener-signup">Become a listener</Link>
      </p>
    </>
  );
}

export default Home;
