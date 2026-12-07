import { useState } from 'react';
import { Clock, HeartHandshake } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Alert from './Alert';

/** What every companion promises before they can take sessions. */
const PLEDGE = [
  'I will listen without judging, and let the other person lead.',
  'I won’t give medical, legal or financial advice, and I’ll point people to emergency help when they need it.',
  'I will keep what I hear private, and never record a session.',
  'I won’t ask for or share contact details, money or meetings outside Unmute.',
  'I will end a session and report it if someone is abusive or in danger.',
];

/**
 * A companion's application, shown on the Listen page until an admin approves them: the pledge to take,
 * then a note that it's being reviewed (or that it wasn't approved).
 *
 * @returns {import('react').ReactElement} The pledge form or the status note.
 */
export default function CompanionApplication() {
  const { user, refresh } = useAuth();
  const [agree, setAgree] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  /**
   * Takes the pledge, then reloads the account so the page moves on.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await api.post('/api/listener/pledge', { agree });
      await refresh();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  if (user.companionStatus === 'declined') {
    return (
      <section className="card stack" aria-labelledby="application-heading">
        <h2 className="card__title" id="application-heading">Your application</h2>
        <p>Thank you for applying. We weren't able to approve you as a companion right now.</p>
      </section>
    );
  }

  if (user.pledged) {
    return (
      <section className="card stack" aria-labelledby="application-heading">
        <span className="empty__icon"><Clock size={28} aria-hidden="true" /></span>
        <h2 className="card__title" id="application-heading">We're reviewing your application</h2>
        <p>
          Thank you for taking the pledge. Our team checks every new companion before they can take sessions.
          We'll email you as soon as you're approved.
        </p>
      </section>
    );
  }

  return (
    <form className="card stack" onSubmit={submit} aria-labelledby="pledge-heading">
      <span className="empty__icon"><HeartHandshake size={28} aria-hidden="true" /></span>
      <h2 className="card__title" id="pledge-heading">The companion pledge</h2>
      <p>Before you can listen, please read and agree to this. Then our team will review your application.</p>
      <ul className="pledge">
        {PLEDGE.map((line) => <li key={line}>{line}</li>)}
      </ul>
      {error && <Alert tone="error">{error}</Alert>}
      <label className="check">
        <input type="checkbox" checked={agree} onChange={(e) => setAgree(e.target.checked)} />
        <span>I agree to the companion pledge</span>
      </label>
      <button type="submit" className="btn btn--primary" disabled={!agree || busy}>
        {busy ? 'Saving…' : 'Take the pledge'}
      </button>
    </form>
  );
}
