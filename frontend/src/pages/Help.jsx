import { Link } from 'react-router-dom';
import { HeartHandshake, Plus } from 'lucide-react';
import HelplinePicker from '../components/HelplinePicker';
import { FREE_MINUTES } from '../session/options';

const FAQ = [
  {
    q: 'How does a session work?',
    a: (
      <ol>
        <li>Pick a language and how long you want to talk.</li>
        <li>Confirm your session.</li>
        <li>Add a name if you like, or stay anonymous, and join.</li>
      </ol>
    ),
  },
  {
    q: "What if it doesn't feel right?",
    a: (
      <p>
        End the session within the first {FREE_MINUTES} minutes and you won't be charged anything. The session
        screen shows how long you have left to decide.
      </p>
    ),
  },
  {
    q: 'Can I talk for longer?',
    a: <p>Yes. Tap “Add time” during a session to add 5, 10 or 15 minutes.</p>,
  },
  {
    q: 'Do I need an account?',
    a: (
      <p>
        No. You can start a session without one. With an account, your past sessions are kept in History.{' '}
        <Link to="/signup">Create one</Link>.
      </p>
    ),
  },
  {
    q: 'How do I become a companion?',
    a: (
      <p>
        Companions are the people who listen. <Link to="/listener-signup">Sign up as a companion</Link>, then
        log in with “I want to listen”.
      </p>
    ),
  },
  {
    q: 'Is it private?',
    a: (
      <p>
        Your companion only sees the name you choose to share, if any. Passwords are stored hashed and never
        shown to anyone.
      </p>
    ),
  },
  {
    q: "What isn't ready yet?",
    a: <p>Voice calling and real payments are still being built. Checkout is a demo and takes no money.</p>,
  },
];

function Help() {
  return (
    <div className="wide split split--help">
      <div className="split__intro">
        <header className="page-head page-head--start">
          <h1>Help</h1>
        </header>

        <section className="crisis" aria-labelledby="crisis-heading">
          <HeartHandshake size={22} aria-hidden="true" />
          <div>
            <h2 id="crisis-heading">If you need help right now</h2>
            <p>
              Unmute isn't an emergency service. If you're in danger, call <a href="tel:112">112</a>, or the free
              Tele‑MANAS helpline on <a href="tel:14416">14416</a>.
            </p>
            <p className="crisis__more">
              Outside India? <HelplinePicker align="start" />
            </p>
          </div>
        </section>
      </div>

      <div className="split__main faq">
        {FAQ.map(({ q, a }) => (
          <details key={q}>
            <summary>
              {q}
              <Plus size={18} aria-hidden="true" />
            </summary>
            <div>{a}</div>
          </details>
        ))}
      </div>
    </div>
  );
}

export default Help;
