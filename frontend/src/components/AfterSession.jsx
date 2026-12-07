import { useState } from 'react';
import { Flag, UserX } from 'lucide-react';
import { api } from '../api/client';
import Alert from './Alert';
import ReportDialog from './ReportDialog';

/** The five answers to "How did it feel?", from worst to best. */
const FEELINGS = [
  { value: 1, label: 'Not good' },
  { value: 2, label: 'Not great' },
  { value: 3, label: 'Okay' },
  { value: 4, label: 'Good' },
  { value: 5, label: 'Really helped' },
];

/**
 * "How did it feel?": a 1 to 5 rating and an optional comment, once a session has ended. Shows a thank-you
 * once given, with a way to change it.
 *
 * @param {object} props
 * @param {number} props.sessionId - The session.
 * @param {number | null} props.initialRating - The rating already given, or null.
 * @param {'talker' | 'companion'} props.role - Whose feedback it is; the question is worded for them.
 * @returns {import('react').ReactElement} The form or the thank-you.
 */
export function FeedbackForm({ sessionId, initialRating, role }) {
  const [rating, setRating] = useState(initialRating ?? 0);
  const [comment, setComment] = useState('');
  const [done, setDone] = useState(Boolean(initialRating));
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  /**
   * Sends the feedback.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once sent or failed.
   */
  const submit = async (e) => {
    e.preventDefault();
    if (!rating) {
      setError('Choose how it felt.');
      return;
    }
    setError('');
    setBusy(true);
    try {
      await api.post(`/api/sessions/${sessionId}/feedback`, { rating, comment: comment.trim() });
      setDone(true);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  if (done) {
    return (
      <p className="feedback-thanks" role="status">
        Thank you for telling us. You said: <strong>{FEELINGS[rating - 1]?.label}</strong>.{' '}
        <button type="button" className="link-btn" onClick={() => setDone(false)}>Change</button>
      </p>
    );
  }

  return (
    <form className="feedback stack" onSubmit={submit}>
      {error && <Alert tone="error">{error}</Alert>}
      <fieldset className="fieldset">
        <legend className="field__label legend">
          {role === 'talker' ? 'How did it feel?' : 'How did the session go for you?'}
        </legend>
        <div className="feelings">
          {FEELINGS.map((f) => (
            <label key={f.value} className="feeling">
              <input type="radio" name={`feeling-${sessionId}`} value={f.value} checked={rating === f.value}
                     onChange={() => setRating(f.value)} />
              <span className="feeling__dot" aria-hidden="true">{f.value}</span>
              <span className="feeling__label">{f.label}</span>
            </label>
          ))}
        </div>
      </fieldset>
      <div className="field">
        <label className="field__label" htmlFor={`feedback-comment-${sessionId}`}>Anything else? (optional)</label>
        <textarea id={`feedback-comment-${sessionId}`} className="input textarea" rows={2} maxLength={500}
                  value={comment} onChange={(e) => setComment(e.target.value)} />
      </div>
      <button type="submit" className="btn btn--secondary" disabled={busy}>{busy ? 'Sending…' : 'Send'}</button>
    </form>
  );
}

/**
 * "Something wrong?": report or block the other person in a session.
 *
 * @param {object} props
 * @param {number} props.sessionId - The session.
 * @param {string} props.name - The other person as you knew them.
 * @returns {import('react').ReactElement} The two buttons, with the report dialog and block confirmation.
 */
export function ReportOrBlock({ sessionId, name }) {
  const [reporting, setReporting] = useState(false);
  const [confirmingBlock, setConfirmingBlock] = useState(false);
  const [blocked, setBlocked] = useState(false);
  const [error, setError] = useState('');

  /**
   * Blocks the other person.
   *
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const block = async () => {
    setError('');
    try {
      await api.post(`/api/sessions/${sessionId}/block`);
      setBlocked(true);
      setConfirmingBlock(false);
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="safety-row">
      {error && <Alert tone="error">{error}</Alert>}
      {blocked ? (
        <p className="muted" role="status">You won't be matched with {name} again.</p>
      ) : confirmingBlock ? (
        <div className="safety-confirm" role="group" aria-label={`Block ${name}?`}>
          <span>Block {name}? You won't be matched again.</span>
          <button type="button" className="btn btn--quiet btn--sm" onClick={() => setConfirmingBlock(false)}>Cancel</button>
          <button type="button" className="btn btn--danger btn--sm" onClick={block}>Block</button>
        </div>
      ) : (
        <>
          <span className="muted">Something wrong?</span>
          <button type="button" className="btn btn--quiet btn--sm" onClick={() => setReporting(true)}>
            <Flag size={16} aria-hidden="true" /> Report
          </button>
          <button type="button" className="btn btn--quiet btn--sm" onClick={() => setConfirmingBlock(true)}>
            <UserX size={16} aria-hidden="true" /> Block
          </button>
        </>
      )}
      {reporting && (
        <ReportDialog sessionId={sessionId} name={name} onClose={() => setReporting(false)}
                      onDone={(alsoBlocked) => alsoBlocked && setBlocked(true)} />
      )}
    </div>
  );
}
