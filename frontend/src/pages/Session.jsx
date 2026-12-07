import { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { CircleCheck, Headphones, Plus, PhoneOff } from 'lucide-react';
import { api } from '../api/client';
import { FeedbackForm, ReportOrBlock } from '../components/AfterSession';
import Alert from '../components/Alert';
import Ring, { secondsLeft, secondsTalked } from '../components/Ring';
import { clockOffset, usePolling } from '../hooks/usePolling';
import { useNow } from '../hooks/useNow';
import { CLOSED, loadSession } from '../session/live';
import { useSession } from '../session/SessionContext';
import {
  EXTENSIONS, FREE_PERCENT, MAX_TOTAL_MINUTES, extensionPrice, formatCents, formatClock, formatPrice, formatSpan,
} from '../session/options';


// ---------------------------------------------------------------- waiting for a companion

/**
 * The waiting screen, before a companion joins: what's being booked, how long it's waited, and, when
 * asking for someone by name, whether they're online, away (and were notified) or said no. Offers
 * "Anyone is fine" and a free cancel.
 *
 * @param {object} props
 * @param {import('../session/live').SessionView} props.view - The session, as the server last reported it.
 * @param {number} props.now - The server's current time in milliseconds.
 * @param {(action: () => Promise<any>) => Promise<void>} props.act - Runs an action and shows its result.
 * @param {boolean} props.busy - True while an action is running.
 * @returns {import('react').ReactElement} The waiting screen.
 */
function Waiting({ view, now, act, busy }) {
  const wanted = view.requestedCompanion;
  const waited = Math.max(0, Math.floor((now - Date.parse(view.requestedAt)) / 1000));

  let note = 'We’ve let companions who speak this language know.';
  if (wanted) {
    if (view.requestDeclined) note = `${wanted.name} can’t take this one right now.`;
    else if (wanted.online) note = `${wanted.name} is online. We’ve asked them.`;
    else note = `${wanted.name} is away right now. We’ve sent them a notification, and they can join as soon as they see it.`;
  }

  return (
    <div className="center">
      <header className="page-head">
        <h1>{wanted && !view.requestDeclined ? `Asking ${wanted.name}…` : 'Finding a companion…'}</h1>
        <p>{view.language} · {view.minutes} min</p>
      </header>

      <Ring>
        <Headphones size={34} aria-hidden="true" className="ring__icon" />
        <span className="ring__label" role="timer">Waiting {formatClock(waited)}</span>
      </Ring>

      <p className="waiting-note" role="status">{note}</p>

      <div className="btn-row">
        {wanted && (
          <button type="button" className={`btn btn--lg ${view.requestDeclined ? 'btn--primary' : 'btn--secondary'}`}
                  disabled={busy} onClick={() => act(() => api.post(`/api/sessions/${view.id}/anyone`))}>
            Anyone is fine
          </button>
        )}
        <button type="button" className="btn btn--quiet btn--lg" disabled={busy}
                onClick={() => act(() => api.post(`/api/sessions/${view.id}/end`))}>
          Cancel
        </button>
      </div>
      <p className="muted">Cancelling now is free. Your time starts when a companion joins.</p>
    </div>
  );
}

// ---------------------------------------------------------------- live

/**
 * The live session: the timer, Add time (which waits for the companion's yes), the companion's
 * answer, the free-window countdown, and End session with a confirm step.
 *
 * @param {object} props
 * @param {import('../session/live').SessionView} props.view - The session, as the server last reported it.
 * @param {number} props.now - The server's current time in milliseconds.
 * @param {(action: () => Promise<any>) => Promise<void>} props.act - Runs an action and shows its result.
 * @param {boolean} props.busy - True while an action is running.
 * @returns {import('react').ReactElement} The live screen.
 */
function Live({ view, now, act, busy }) {
  const [confirming, setConfirming] = useState(false);
  const [adding, setAdding] = useState(false);
  // Set when this screen asks for more time; the answer is shown until dismissed.
  const [awaiting, setAwaiting] = useState(false);

  const left = secondsLeft(view, now);
  const freeLeft = Math.max(0, view.freeSeconds - secondsTalked(view, now));
  const name = view.companion?.name ?? 'your companion';
  const extensions = EXTENSIONS.filter((m) => view.minutes + m <= MAX_TOTAL_MINUTES);
  const answer = awaiting && view.pendingExtension == null ? view.lastExtension : null;

  /**
   * Asks the companion for more time, then waits for their answer.
   *
   * @param {number} minutes - Minutes to ask for.
   * @returns {Promise<void>} Resolves once the request is sent or failed.
   */
  const askForTime = (minutes) =>
    act(async () => {
      const next = await api.post(`/api/sessions/${view.id}/extend`, { minutes });
      setAdding(false);
      setAwaiting(true);
      return next;
    });

  return (
    <div className="center">
      <header className="page-head">
        <h1>You're in session</h1>
        <p>With {name} · {view.language}</p>
      </header>

      <Ring secondsLeft={left} total={view.minutes * 60} label="remaining" />

      {view.pendingExtension != null ? (
        <div className="pending" role="status">
          <span className="pending__dot" aria-hidden="true" />
          <span>Waiting for {name} to accept <strong>+{view.pendingExtension} min</strong>…</span>
          <button type="button" className="btn btn--quiet btn--sm" disabled={busy}
                  onClick={() => act(async () => {
                    setAwaiting(false);
                    return api.post(`/api/sessions/${view.id}/extend/withdraw`);
                  })}>
            Withdraw
          </button>
        </div>
      ) : answer ? (
        <div className="answer">
          <Alert tone={answer.accepted ? 'success' : 'info'}>
            {answer.accepted
              ? `${name} said yes. ${answer.minutes} minutes added.`
              : `${name} can’t stay longer this time. Your session ends as planned.`}{' '}
            <button type="button" className="link-btn" onClick={() => setAwaiting(false)}>OK</button>
          </Alert>
        </div>
      ) : null}

      {confirming ? (
        <div className="confirm" role="group" aria-label="End the session?">
          <p>End the session now?{freeLeft > 0 && ' You won’t be charged.'}</p>
          <div className="btn-row">
            <button type="button" className="btn btn--secondary" onClick={() => setConfirming(false)}>
              Keep talking
            </button>
            <button type="button" className="btn btn--danger" disabled={busy}
                    onClick={() => act(() => api.post(`/api/sessions/${view.id}/end`))}>
              <PhoneOff size={18} aria-hidden="true" />
              End now
            </button>
          </div>
        </div>
      ) : (
        <>
          <div className="btn-row">
            {extensions.length > 0 && view.pendingExtension == null && (
              <button type="button" className="btn btn--secondary btn--lg" aria-expanded={adding}
                      onClick={() => setAdding((a) => !a)}>
                <Plus size={18} aria-hidden="true" />
                Add time
              </button>
            )}
            <button type="button" className="btn btn--quiet btn--lg" onClick={() => setConfirming(true)}>
              <PhoneOff size={18} aria-hidden="true" />
              End session
            </button>
          </div>

          {adding && (
            <div className="extend-box">
              <div className="extend" role="group" aria-label="Add time">
                {extensions.map((m) => (
                  <button key={m} type="button" className="extend__option" disabled={busy}
                          onClick={() => askForTime(m)}>
                    <strong>+{m} min</strong>
                    <span>{formatPrice(extensionPrice(m))}</span>
                  </button>
                ))}
              </div>
              <p className="muted">{name} will be asked first. You're only charged if they say yes.</p>
            </div>
          )}

          {freeLeft > 0 && (
            <p className="free-window">
              Not the right fit? End in the next <strong>{formatClock(freeLeft)}</strong> and pay nothing.
            </p>
          )}
        </>
      )}

      <div className="session-note">
        <Alert>Voice calling is on its way. For now, this screen keeps time for your session.</Alert>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- after

/**
 * After the session: who it was with, how long, what it cost and why (free under 15%, or only the
 * minutes talked when the companion ended early), plus "Talk to them again" and History. A cancelled
 * booking gets a short note instead.
 *
 * @param {object} props
 * @param {import('../session/live').SessionView} props.view - The session, as the server last reported it.
 * @param {(to: string) => void} props.done - Leaves for the given path, forgetting the booking.
 * @param {() => void} props.talkAgain - Starts a new booking with the same companion.
 * @returns {import('react').ReactElement} The summary.
 */
function Summary({ view, done, talkAgain }) {
  if (view.status === 'cancelled') {
    return (
      <div className="center">
        <header className="page-head">
          <h1>Session cancelled</h1>
          <p>No companion joined, so nothing was charged.</p>
        </header>
        <button type="button" className="btn btn--primary btn--lg" onClick={() => done('/')}>Back home</button>
      </div>
    );
  }

  const name = view.companion?.name;
  const talked = secondsTalked(view, Date.parse(view.endedAt));
  let ending = 'It takes courage to say things out loud.';
  if (view.endedBy === 'companion') ending = `${name} ended the session.`;
  if (view.endedBy === 'time') ending = 'Your time is up.';

  return (
    <div className="center">
      <span className="summary-icon"><CircleCheck size={32} aria-hidden="true" /></span>
      <header className="page-head">
        <h1>Thank you for talking</h1>
        <p>{ending}</p>
      </header>

      <div className="card stack">
        <div className="summary">
          {name && <div className="summary__row"><span>Companion</span><strong>{name}</strong></div>}
          <div className="summary__row"><span>Language</span><strong>{view.language}</strong></div>
          <div className="summary__row">
            <span>Talked for</span><strong>{talked < 60 ? 'Under a minute' : formatSpan(talked - (talked % 60))}</strong>
          </div>
          <div className="summary__row summary__row--total">
            <span>Charged</span><strong>{formatCents(view.refunded ? 0 : view.amountCents)}</strong>
          </div>
        </div>
        {view.endedBy === 'companion' && !view.refunded && (
          <Alert tone="success">
            {name} ended early, so you only pay for the minutes you talked, not the full {view.minutes}.
          </Alert>
        )}
        {view.refunded && (
          <Alert tone="success">
            You talked for less than {FREE_PERCENT}% of the {view.bookedMinutes} minutes you booked, so this one is
            free.
          </Alert>
        )}
        <div className="btn-row">
          {name && (
            <button type="button" className="btn btn--primary btn--lg" onClick={talkAgain}>
              Talk to {name} again
            </button>
          )}
          <button type="button" className={`btn btn--lg ${name ? 'btn--secondary' : 'btn--primary'}`}
                  onClick={() => done('/history')}>
            See history
          </button>
        </div>
      </div>

      {name && (
        <div className="card stack after-session">
          <FeedbackForm sessionId={view.id} initialRating={view.myRating} role="talker" />
          <ReportOrBlock sessionId={view.id} name={name} />
        </div>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- the page

/**
 * Follows the booked session on the server, polling every couple of seconds: waiting for a companion,
 * live, then a summary.
 *
 * @returns {import('react').ReactElement | null} The current stage, a loading note, or a redirect home when
 *   nothing is booked.
 */
function Session() {
  const { session, finish, askFor } = useSession();
  const navigate = useNavigate();
  const id = session.recordId;
  const [leaving, setLeaving] = useState(false);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState('');
  const [closed, setClosed] = useState(false);

  const { data: view, setData, error } = usePolling(
    async () => {
      const next = await loadSession(id);
      if (CLOSED.includes(next.status)) setClosed(true);
      return next;
    },
    { enabled: Boolean(id) && !closed && !leaving },
  );
  const now = useNow(view?.offset ?? 0);

  // Navigation is a transition, so the cleared booking renders first: show nothing meanwhile
  // instead of bouncing home.
  if (leaving) return null;
  if (!id) return <Navigate to="/" replace />;
  if (!view) return error ? <Alert tone="error">{error}</Alert> : <p className="muted center" role="status">Connecting…</p>;

  /**
   * Runs an action against the session and shows its result straight away, or its error.
   *
   * @param {() => Promise<import('../session/live').SessionView | null>} action - The action; returns the session afterwards.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const act = async (action) => {
    setActionError('');
    setBusy(true);
    try {
      const next = await action();
      if (next) {
        setData({ ...next, offset: clockOffset(next) });
        if (CLOSED.includes(next.status)) setClosed(true);
      }
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusy(false);
    }
  };

  /**
   * Leaves the session screen and forgets the booking. Renders nothing meanwhile so the cleared booking
   * doesn't bounce the page home first.
   *
   * @param {string} to - Where to go, such as '/' or '/history'.
   */
  const done = (to) => {
    setLeaving(true);
    finish();
    navigate(to);
  };

  /**
   * Starts a new booking with the same companion and goes to Home.
   */
  const talkAgain = () => {
    setLeaving(true);
    finish();
    askFor({ id: view.companion.id, name: view.companion.name });
    navigate('/');
  };

  return (
    <>
      {actionError && <div className="session-note"><Alert tone="error">{actionError}</Alert></div>}
      {view.status === 'waiting' && <Waiting view={view} now={now} act={act} busy={busy} />}
      {view.status === 'active' && <Live view={view} now={now} act={act} busy={busy} />}
      {CLOSED.includes(view.status) && <Summary view={view} done={done} talkAgain={talkAgain} />}
    </>
  );
}

export default Session;
