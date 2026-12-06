import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useSession } from '../session/SessionContext';
import { DURATIONS, LANGUAGES } from '../session/options';

const INTRO_KEY = 'hasSeenIntro';

// The mic-unmute intro plays once per browser, and never for people who prefer reduced motion.
function shouldPlayIntro() {
  if (localStorage.getItem(INTRO_KEY) === 'true') return false;
  return !window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
}

function Intro({ onDone }) {
  const [stage, setStage] = useState(0); // 0: muted mic, 1: unmuted, 2: fading out

  useEffect(() => {
    const timers = [
      setTimeout(() => setStage(1), 1500),
      setTimeout(() => setStage(2), 3000),
      setTimeout(onDone, 4000),
    ];
    return () => timers.forEach(clearTimeout);
  }, [onDone]);

  return (
    <div className={`intro${stage === 2 ? ' fade-out' : ''}`} aria-hidden="true">
      <h1>Unmute</h1>
      <div className="mic-container">
        <i className="fa-solid fa-microphone mic-icon" />
        <i className={`fa-solid fa-microphone-slash mic-slash${stage >= 1 ? ' fade-out' : ''}`} />
      </div>
    </div>
  );
}

function Home() {
  const { session, choose } = useSession();
  const navigate = useNavigate();
  const [showIntro, setShowIntro] = useState(shouldPlayIntro);
  const [language, setLanguage] = useState(session.language);
  const [duration, setDuration] = useState(session.duration);

  const finishIntro = useCallback(() => setShowIntro(false), []);

  useEffect(() => {
    localStorage.setItem(INTRO_KEY, 'true');
  }, []);

  if (showIntro) return <Intro onDone={finishIntro} />;

  const handleSubmit = (e) => {
    e.preventDefault();
    choose(language, duration);
    navigate('/payment');
  };

  return (
    <form className="create-session fade-in" onSubmit={handleSubmit}>
      <h2 className="session-title">Create Session</h2>
      <div className="dropdowns">
        <label className="select-container">
          language
          <select value={language} onChange={(e) => setLanguage(e.target.value)}>
            {LANGUAGES.map((l) => <option key={l} value={l}>{l}</option>)}
          </select>
        </label>
        <label className="select-container">
          duration
          <select value={duration} onChange={(e) => setDuration(Number(e.target.value))}>
            {DURATIONS.map((d) => <option key={d} value={d}>{d} mins</option>)}
          </select>
        </label>
      </div>
      <button type="submit" className="unmute-btn pulse">Unmute</button>
    </form>
  );
}

export default Home;
