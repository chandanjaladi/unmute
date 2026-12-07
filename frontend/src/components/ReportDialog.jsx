import { useState } from 'react';
import { api } from '../api/client';
import Alert from './Alert';
import Dialog from './Dialog';

/** The reasons someone can be reported, with how each is shown. */
const REASONS = [
  { value: 'HARASSMENT', label: 'Rude, threatening or bullying' },
  { value: 'INAPPROPRIATE', label: 'Sexual or otherwise inappropriate' },
  { value: 'UNSAFE', label: 'I’m worried about someone’s safety' },
  { value: 'SCAM', label: 'Asked for money, contact details or to talk elsewhere' },
  { value: 'OTHER', label: 'Something else' },
];

/**
 * Reporting the other person in a session, for our team to review, with the option to block them too.
 *
 * @param {object} props
 * @param {number} props.sessionId - The session.
 * @param {string} props.name - The other person as you knew them, such as "Lena" or "Anonymous".
 * @param {() => void} props.onClose - Called to close the dialog.
 * @param {(blocked: boolean) => void} [props.onDone] - Called after reporting, saying whether they were blocked too.
 * @returns {import('react').ReactElement} The dialog.
 */
export default function ReportDialog({ sessionId, name, onClose, onDone }) {
  const [reason, setReason] = useState('');
  const [details, setDetails] = useState('');
  const [alsoBlock, setAlsoBlock] = useState(true);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  /**
   * Sends the report.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once sent or failed.
   */
  const submit = async (e) => {
    e.preventDefault();
    if (!reason) {
      setError('Choose what happened.');
      return;
    }
    setError('');
    setBusy(true);
    try {
      await api.post(`/api/sessions/${sessionId}/report`, { reason, details: details.trim(), alsoBlock });
      setSent(true);
      onDone?.(alsoBlock);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog title={sent ? 'Thank you for telling us' : `Report ${name}`} onClose={onClose}>
      {sent ? (
        <div className="stack">
          <p>
            Our team will look into it. {alsoBlock && `You won’t be matched with ${name} again.`} If you're in
            danger, please call your local emergency number.
          </p>
          <button type="button" className="btn btn--primary" onClick={onClose}>Done</button>
        </div>
      ) : (
        <form className="stack" onSubmit={submit}>
          {error && <Alert tone="error">{error}</Alert>}
          <fieldset className="fieldset">
            <legend className="field__label legend">What happened?</legend>
            <div className="options">
              {REASONS.map((r) => (
                <label key={r.value} className="option">
                  <input type="radio" name="reason" value={r.value} checked={reason === r.value}
                         onChange={() => setReason(r.value)} />
                  <span>{r.label}</span>
                </label>
              ))}
            </div>
          </fieldset>
          <div className="field">
            <label className="field__label" htmlFor="report-details">Tell us more (optional)</label>
            <textarea id="report-details" className="input textarea" rows={3} maxLength={1000} value={details}
                      onChange={(e) => setDetails(e.target.value)} />
          </div>
          <label className="check">
            <input type="checkbox" checked={alsoBlock} onChange={(e) => setAlsoBlock(e.target.checked)} />
            <span>Also block {name}, so we never match you again</span>
          </label>
          <div className="btn-row btn-row--end">
            <button type="button" className="btn btn--quiet" onClick={onClose}>Cancel</button>
            <button type="submit" className="btn btn--danger" disabled={busy}>{busy ? 'Sending…' : 'Send report'}</button>
          </div>
        </form>
      )}
    </Dialog>
  );
}
