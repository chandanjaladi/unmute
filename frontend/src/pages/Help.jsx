import { Link } from 'react-router-dom';
import { HeartHandshake, Plus } from 'lucide-react';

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
    q: 'Do I need an account?',
    a: (
      <p>
        No. You can start a session without one. An account keeps your details and, later, your history.{' '}
        <Link to="/signup">Create one</Link>.
      </p>
    ),
  },
  {
    q: 'How do I become a listener?',
    a: (
      <p>
        Create a <Link to="/listener-signup">listener account</Link>, then log in with the Listener option.
      </p>
    ),
  },
  {
    q: 'Is it private?',
    a: (
      <p>
        Your listener only sees the name you choose to share, if any. Passwords are stored hashed and never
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
    <>
      <header className="page-head">
        <h1>Help</h1>
      </header>

      <section className="crisis" aria-labelledby="crisis-heading">
        <HeartHandshake size={22} aria-hidden="true" />
        <div>
          <h2 id="crisis-heading">If you need help right now</h2>
          <p>
            Unmute isn't an emergency service. If you're in danger, call <a href="tel:112">112</a>, or the free
            Tele‑MANAS helpline on <a href="tel:14416">14416</a>. Outside India, call your local emergency number.
          </p>
        </div>
      </section>

      <div className="faq">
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
    </>
  );
}

export default Help;
