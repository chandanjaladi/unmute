import { Link } from 'react-router-dom';
import { HeartHandshake, Plus } from 'lucide-react';
import { CrisisDetails, useHelpline } from '../components/CrisisNumbers';
import HelplinePicker from '../components/HelplinePicker';
import { FREE_PERCENT, formatSpan, freeSeconds } from '../session/options';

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
        If you talk for less than {FREE_PERCENT}% of the time you booked ({formatSpan(freeSeconds(30))} of a
        30-minute session), you won't be charged. The session screen shows how long you have left to decide.
        Cancelling before a companion joins is always free.
      </p>
    ),
  },
  {
    q: 'Can I talk for longer?',
    a: (
      <p>
        Yes. Tap “Add time” during a session and choose 5, 10 or 15 minutes. Your companion is asked first, and
        you're only charged if they say yes.
      </p>
    ),
  },
  {
    q: 'What if my companion has to leave early?',
    a: (
      <p>
        Then you only pay for the minutes you talked, plus the small service fee, never the full time you
        booked. If you end it yourself, you pay for the time you booked.
      </p>
    ),
  },
  {
    q: 'Can I talk to the same companion again?',
    a: (
      <p>
        Yes. After a session, or from History, choose “Talk to them again”. We ask that companion first. If
        they're away or can't take it, you can open it to anyone instead.
      </p>
    ),
  },
  {
    q: 'Do I need an account?',
    a: (
      <p>
        Yes, so we can connect you with a companion and keep your History. Your companion never sees your account,
        only the name you choose for the session, or “Anonymous”. <Link to="/signup">Create one</Link>.
      </p>
    ),
  },
  {
    q: 'How do I become a companion?',
    a: (
      <p>
        Companions are the people who listen. <Link to="/listener-signup">Sign up as a companion</Link>, log in
        with “I want to listen”, then switch on “Available to listen” and pick your languages.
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
    a: <p>Real payments are still being built. Checkout is a demo and takes no money, and companions' transfers are recorded but not paid out yet.</p>,
  },
];

/**
 * Help: crisis numbers for where the person is (with a way to find other countries' numbers), then
 * answers to common questions.
 *
 * @returns {import('react').ReactElement} The help page.
 */
function Help() {
  const helpline = useHelpline();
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
            <CrisisDetails />
            <p className="crisis__more">
              {helpline ? 'Somewhere else?' : 'Where are you?'}{' '}
              <HelplinePicker align="start" label={helpline ? 'Other countries' : 'Find your helpline'} />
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
