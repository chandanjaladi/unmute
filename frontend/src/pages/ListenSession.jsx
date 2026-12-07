import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { CircleCheck, PhoneOff } from 'lucide-react';
import { api } from '../api/client';
import { FeedbackForm, ReportOrBlock } from '../components/AfterSession';
import Alert from '../components/Alert';
import CallPanel from '../components/CallPanel';
import Ring, { secondsLeft, secondsTalked } from '../components/Ring';
import { clockOffset, usePolling } from '../hooks/usePolling';
import { useNow } from '../hooks/useNow';
import { formatCents, formatSpan } from '../session/options';
import { CLOSED, loadSession } from '../session/live';

/**
 * The companion's view of a session: the same timer, answering requests for more time (with what
 * saying yes pays), ending it, and a summary of what they earned. The companion only ever sees the
 * name the talker chose to share.
 *
 * @returns {import('react').ReactElement} The session screen or its summary.
 */
function ListenSession() {
  const { id } = useParams();
  const [closed, setClosed] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState('');

  const { data: view, setData, error } = usePolling(
    async () => {
      const next = await loadSession(id);
      if (CLOSED.includes(next.status)) setClosed(true);
      return next;
    },
    { enabled: !closed },
  );
  const now = useNow(view?.offset ?? 0);

  if (!view) return error ? <Alert tone="error">{error}</Alert> : <p className="muted center" role="status">Connecting…</p>;

  const who = view.displayName || 'Anonymous';

  /**
   * Sends an action for this session and shows the result straight away.
   *
   * @param {'extension' | 'end'} path - The action, after /api/sessions/:id/.
   * @param {object} [body] - What to send, such as {accept: true}.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const act = async (path, body) => {
    setActionError('');
    setBusy(true);
    try {
      const next = await api.post(`/api/sessions/${view.id}/${path}`, body);
      setData({ ...next, offset: clockOffset(next) });
      if (CLOSED.includes(next.status)) setClosed(true);
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusy(false);
    }
  };

  if (CLOSED.includes(view.status)) {
    const talked = view.connectedAt ? secondsTalked(view, Date.parse(view.endedAt)) : 0;
    let ending = 'Thank you for being there.';
    if (view.endedBy === 'talker') ending = `${who} ended the session.`;
    if (view.endedBy === 'time') ending = 'The time is up.';
    return (
      <div className="center">
        <span className="summary-icon"><CircleCheck size={32} aria-hidden="true" /></span>
        <header className="page-head">
          <h1>Thank you for listening</h1>
          <p>{ending}</p>
        </header>
        <div className="card stack">
          <div className="summary">
            <div className="summary__row"><span>With</span><strong>{who}</strong></div>
            <div className="summary__row">
              <span>Listened for</span>
              <strong>{talked < 60 ? 'Under a minute' : formatSpan(talked - (talked % 60))}</strong>
            </div>
            {view.status === 'ended' && (
              <div className="summary__row summary__row--total">
                <span>You earned</span><strong>{formatCents(view.earningsCents ?? 0)}</strong>
              </div>
            )}
          </div>
          {view.status === 'ended' && view.endedBy === 'companion' && !view.refunded && (
            <Alert>
              You ended early, so you're paid for the minutes you listened, and {who} only pays for those.
            </Alert>
          )}
          {view.status === 'ended' && view.refunded && (
            <Alert>
              {who} ended early, so the session was free for them. Unmute pays you for the minutes you listened.
            </Alert>
          )}
          <div className="btn-row">
            <Link to="/listen" className="btn btn--primary btn--lg">Back to Listen</Link>
            <Link to="/earnings" className="btn btn--secondary btn--lg">See earnings</Link>
          </div>
        </div>
        {view.status === 'ended' && (
          <div className="card stack after-session">
            <FeedbackForm sessionId={view.id} initialRating={view.myRating} role="companion" />
            <ReportOrBlock sessionId={view.id} name={who} />
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="center">
      <header className="page-head">
        <h1>You're listening</h1>
        <p>With {who} · {view.language} · you earn {formatCents(view.earningsCents ?? 0)}</p>
      </header>

      <Ring secondsLeft={secondsLeft(view, now)} total={view.minutes * 60} label="remaining" />

      {actionError && <div className="session-note"><Alert tone="error">{actionError}</Alert></div>}

      {view.pendingExtension != null && (
        <div className="ask" role="alertdialog" aria-label="Request for more time">
          <p>
            <strong>{who}</strong> would like <strong>{view.pendingExtension} more minutes</strong>.
          </p>
          <p className="ask__pay">Saying yes adds {formatCents(view.pendingEarningsCents ?? 0)} to what you earn.</p>
          <div className="btn-row">
            <button type="button" className="btn btn--secondary" disabled={busy}
                    onClick={() => act('extension', { accept: false })}>
              Not this time
            </button>
            <button type="button" className="btn btn--primary" disabled={busy}
                    onClick={() => act('extension', { accept: true })}>
              Add {view.pendingExtension} min
            </button>
          </div>
        </div>
      )}

      {confirming ? (
        <div className="confirm" role="group" aria-label="End the session?">
          <p>End the session for both of you?</p>
          <div className="btn-row">
            <button type="button" className="btn btn--secondary" onClick={() => setConfirming(false)}>
              Keep listening
            </button>
            <button type="button" className="btn btn--danger" disabled={busy} onClick={() => act('end')}>
              <PhoneOff size={18} aria-hidden="true" />
              End now
            </button>
          </div>
        </div>
      ) : (
        <button type="button" className="btn btn--quiet btn--lg" onClick={() => setConfirming(true)}>
          <PhoneOff size={18} aria-hidden="true" />
          End session
        </button>
      )}

      <CallPanel sessionId={view.id} name={who} />
    </div>
  );
}

export default ListenSession;
