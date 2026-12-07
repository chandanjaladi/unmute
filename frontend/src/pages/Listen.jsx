import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Headphones, Heart } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import LanguagePicker from '../components/LanguagePicker';
import { usePolling } from '../hooks/usePolling';
import { useNow } from '../hooks/useNow';
import { formatCents, formatClock } from '../session/options';

function RequestCard({ request, now, busy, onAccept, onDecline }) {
  const waited = Math.max(0, Math.floor((now - Date.parse(request.requestedAt)) / 1000));
  const who = request.displayName || 'Anonymous';
  return (
    <li className={`request${request.direct ? ' request--direct' : ''}`}>
      <span className="avatar" aria-hidden="true">{who.charAt(0)}</span>
      <div className="request__body">
        <strong>
          {who}
          <span className="request__pay">You earn {formatCents(request.earningsCents)}</span>
        </strong>
        <span>{request.language} · {request.minutes} min · waiting {formatClock(waited)}</span>
        {request.direct && (
          <span className="request__badge"><Heart size={13} aria-hidden="true" /> Asked for you again</span>
        )}
      </div>
      <div className="request__actions">
        {request.direct && (
          <button type="button" className="btn btn--quiet btn--sm" disabled={busy} onClick={onDecline}>
            Not now
          </button>
        )}
        <button type="button" className="btn btn--primary btn--sm" disabled={busy} onClick={onAccept}
                aria-label={`Accept ${who}`}>
          Accept
        </button>
      </div>
    </li>
  );
}

// The companion's home: say you're available, pick your languages, and take a request.
// The page checks in every couple of seconds, which is also how the server knows you're here.
function Dashboard() {
  const navigate = useNavigate();
  const { data, setData, error, refresh } = usePolling(() => api.get('/api/listener/dashboard'));
  const [draftLanguages, setDraftLanguages] = useState(null);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState('');
  const now = useNow();

  const count = data?.requests.length ?? 0;
  useEffect(() => {
    document.title = count ? `(${count}) Unmute` : 'Unmute';
    return () => {
      document.title = 'Unmute';
    };
  }, [count]);

  if (!data) return error ? <Alert tone="error">{error}</Alert> : <p className="muted center" role="status">Loading…</p>;

  const languages = draftLanguages ?? data.languages;

  const run = async (action) => {
    setActionError('');
    setBusy(true);
    try {
      return await action();
    } catch (err) {
      setActionError(err.message);
      refresh();
      return null;
    } finally {
      setBusy(false);
    }
  };

  const save = (available, nextLanguages) =>
    run(async () => {
      const result = await api.put('/api/listener/availability', { available, languages: nextLanguages });
      setData({ ...data, ...result });
      setDraftLanguages(null);
      refresh();
    });

  const changeLanguages = (next) => {
    setDraftLanguages(next);
    // While available, a change applies straight away (and going to none means going away).
    if (data.available) save(next.length > 0, next);
  };

  const accept = (id) =>
    run(async () => {
      await api.post(`/api/listener/requests/${id}/accept`);
      navigate(`/listen/session/${id}`);
    });

  const decline = (id) =>
    run(async () => {
      await api.post(`/api/listener/requests/${id}/decline`);
      refresh();
    });

  return (
    <div className="split split--listen">
      <div className="split__intro">
        <header className="page-head page-head--start">
          <span className="eyebrow">Companion</span>
          <h1>Listen</h1>
          <p>Be the calm voice someone is hoping for.</p>
        </header>

        <section className="card stack" aria-label="Your availability">
          <button type="button" role="switch" aria-checked={data.available} className="switch" disabled={busy}
                  onClick={() => save(!data.available, languages)}>
            <span className="switch__track" aria-hidden="true"><span className="switch__thumb" /></span>
            <span className="switch__text">
              <strong>{data.available ? 'Available to listen' : 'Away'}</strong>
              <span>{data.available ? 'People who are waiting can reach you.' : 'Switch on when you have time to listen.'}</span>
            </span>
          </button>
          <div className="field">
            <span className="field__label">Languages you can listen in</span>
            <LanguagePicker multiple value={languages} onChange={changeLanguages} label="Languages you can listen in" />
          </div>
        </section>
      </div>

      <div className="split__main">
        {actionError && <div className="stack-gap"><Alert tone="error">{actionError}</Alert></div>}

        {data.activeSessionId ? (
          <div className="card stack center">
            <h2 className="card__title">You're with someone right now</h2>
            <Link to={`/listen/session/${data.activeSessionId}`} className="btn btn--primary btn--lg">
              Return to the session
            </Link>
          </div>
        ) : !data.available && count === 0 ? (
          <div className="card empty">
            <span className="empty__icon"><Headphones size={30} aria-hidden="true" /></span>
            <h2 className="title-md">You're away</h2>
            <p>Switch on “Available to listen” to see people who are waiting to talk.</p>
          </div>
        ) : count === 0 ? (
          <div className="card empty">
            <span className="empty__icon empty__icon--breathe"><Headphones size={30} aria-hidden="true" /></span>
            <h2 className="title-md">No one is waiting</h2>
            <p>Keep this page open. New requests appear here on their own.</p>
          </div>
        ) : (
          <section aria-labelledby="requests-heading">
            <h2 className="section-title" id="requests-heading">
              {!data.available
                ? count === 1 ? 'Someone is asking for you' : `${count} people are asking for you`
                : count === 1 ? '1 person is waiting' : `${count} people are waiting`}
            </h2>
            {!data.available && (
              <p className="muted section-note">
                You're away, but these people asked for you by name. You can still accept.
              </p>
            )}
            <ul className="requests">
              {data.requests.map((r) => (
                <RequestCard key={r.id} request={r} now={now} busy={busy}
                             onAccept={() => accept(r.id)} onDecline={() => decline(r.id)} />
              ))}
            </ul>
          </section>
        )}
      </div>
    </div>
  );
}

function Listen() {
  const { user } = useAuth();
  if (user.role !== 'listener') {
    return (
      <div className="card empty">
        <span className="empty__icon"><Headphones size={30} aria-hidden="true" /></span>
        <h1 className="title-md">This page is for companions</h1>
        <p>Companions listen to people who want to talk. You can sign up as one with a separate account.</p>
        <Link to="/listener-signup" className="btn btn--primary empty__action">Become a companion</Link>
      </div>
    );
  }
  return <Dashboard />;
}

export default Listen;
