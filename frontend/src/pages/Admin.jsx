import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ShieldCheck } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import SplitPage from '../components/SplitPage';

const dateFormat = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' });

/** How each report reason is shown. */
const REASONS = {
  harassment: 'Rude, threatening or bullying',
  inappropriate: 'Sexual or otherwise inappropriate',
  unsafe: 'Worried about someone’s safety',
  scam: 'Money, contact details or talking elsewhere',
  other: 'Something else',
};

/**
 * One report, with the reported account's details and the two decisions an admin can make.
 *
 * @param {object} props
 * @param {object} props.report - The report, as /api/admin/reports gives it.
 * @param {(report: object) => void} props.onReviewed - Called with the report once reviewed.
 * @returns {import('react').ReactElement} The report card.
 */
function ReportCard({ report, onReviewed }) {
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const { reported } = report;
  const open = report.status === 'open';

  /**
   * Dismisses the report, or suspends the reported account.
   *
   * @param {'dismiss' | 'suspend'} action - The decision.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const review = async (action) => {
    setError('');
    setBusy(true);
    try {
      onReviewed(await api.post(`/api/admin/reports/${report.id}/review`, { action, note: note.trim() }));
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  };

  return (
    <li className="card stack review-card">
      <div className="review-card__head">
        <strong>{REASONS[report.reason] ?? report.reason}</strong>
        <span className="muted">{dateFormat.format(new Date(report.createdAt))}</span>
      </div>
      <p>
        Reported by the {report.reporterRole} about <strong>{reported.name || reported.username}</strong>{' '}
        (@{reported.username}, {reported.role === 'listener' ? 'companion' : reported.guest ? 'guest' : 'talker'}).
        {' '}{reported.reportCount === 1 ? 'First report.' : `${reported.reportCount} reports in total.`}
        {reported.suspended && ' Already suspended.'}
      </p>
      <p className="muted">{report.sessionLanguage} session · {report.minutesTogether} min together</p>
      {report.details && <blockquote className="review-card__details">{report.details}</blockquote>}
      {error && <Alert tone="error">{error}</Alert>}
      {open ? (
        <>
          <div className="field">
            <label className="field__label" htmlFor={`note-${report.id}`}>Note (optional)</label>
            <textarea id={`note-${report.id}`} className="input textarea" rows={2} maxLength={1000} value={note}
                      onChange={(e) => setNote(e.target.value)} />
          </div>
          <div className="btn-row btn-row--start">
            <button type="button" className="btn btn--secondary" disabled={busy} onClick={() => review('dismiss')}>
              Dismiss
            </button>
            <button type="button" className="btn btn--danger" disabled={busy} onClick={() => review('suspend')}>
              Suspend {reported.username}
            </button>
          </div>
        </>
      ) : (
        report.reviewNote && <p className="muted">Note: {report.reviewNote}</p>
      )}
    </li>
  );
}

/**
 * One companion application, with approve and decline.
 *
 * @param {object} props
 * @param {object} props.application - The application, as /api/admin/companions gives it.
 * @param {() => void} props.onDecided - Called once approved or declined.
 * @returns {import('react').ReactElement} The application card.
 */
function ApplicationCard({ application, onDecided }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const pending = application.status === 'pending';

  /**
   * Approves or declines the companion; they're emailed the outcome.
   *
   * @param {boolean} approve - True to approve.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const decide = async (approve) => {
    setError('');
    setBusy(true);
    try {
      await api.post(`/api/admin/companions/${application.id}`, { approve });
      onDecided();
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  };

  return (
    <li className="card stack review-card">
      <div className="review-card__head">
        <strong>{application.name}</strong>
        <span className="muted">@{application.username}</span>
      </div>
      <p className="muted">
        {application.email} · {application.languages.length ? application.languages.join(', ') : 'No languages yet'}
      </p>
      <p>
        {application.pledgedAt
          ? `Took the pledge on ${dateFormat.format(new Date(application.pledgedAt))}.`
          : 'Hasn’t taken the pledge yet.'}
      </p>
      {error && <Alert tone="error">{error}</Alert>}
      {pending && (
        <div className="btn-row btn-row--start">
          <button type="button" className="btn btn--primary" disabled={busy || !application.pledgedAt}
                  onClick={() => decide(true)}>
            Approve
          </button>
          <button type="button" className="btn btn--secondary" disabled={busy} onClick={() => decide(false)}>
            Decline
          </button>
        </div>
      )}
    </li>
  );
}

/**
 * The admin's review page: reports to look into, and companions waiting for approval. Only for admins.
 *
 * @returns {import('react').ReactElement} The page, or a note for everyone else.
 */
function Admin() {
  const { user } = useAuth();
  const [tab, setTab] = useState('reports');
  const [status, setStatus] = useState('open');
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');

  const [version, setVersion] = useState(0);

  /** Loads the current list again, after a decision. */
  const reload = () => setVersion((v) => v + 1);

  useEffect(() => {
    if (!user.admin) return undefined;
    let cancelled = false;
    const path = tab === 'reports'
      ? `/api/admin/reports?status=${status}`
      : `/api/admin/companions?status=${status === 'open' ? 'pending' : status}`;
    api.get(path)
      .then((list) => {
        if (!cancelled) {
          setItems(list);
          setError('');
        }
      })
      .catch((err) => !cancelled && setError(err.message));
    return () => {
      cancelled = true;
    };
  }, [user.admin, tab, status, version]);

  if (!user.admin) {
    return (
      <div className="card empty">
        <span className="empty__icon"><ShieldCheck size={30} aria-hidden="true" /></span>
        <h1 className="title-md">This page is for Unmute's team</h1>
        <Link to="/" className="btn btn--primary empty__action">Go home</Link>
      </div>
    );
  }

  const statuses = tab === 'reports'
    ? [['open', 'Open'], ['dismissed', 'Dismissed'], ['actioned', 'Suspended']]
    : [['open', 'Waiting'], ['approved', 'Approved'], ['declined', 'Declined']];

  /**
   * Switches tab, back to its first status.
   *
   * @param {'reports' | 'companions'} next - The tab.
   */
  const switchTab = (next) => {
    setItems(null);
    setTab(next);
    setStatus('open');
  };

  return (
    <SplitPage
      variant="admin"
      aside={
        <>
          <header className="page-head page-head--start">
            <span className="eyebrow">Team</span>
            <h1>Review</h1>
            <p>Reports to look into, and companions waiting for approval.</p>
          </header>
          <div className="segmented" role="tablist" aria-label="What to review">
            <button type="button" role="tab" aria-selected={tab === 'reports'} className="segmented__option"
                    onClick={() => switchTab('reports')}>Reports</button>
            <button type="button" role="tab" aria-selected={tab === 'companions'} className="segmented__option"
                    onClick={() => switchTab('companions')}>Companions</button>
          </div>
          <div className="field">
            <label className="field__label" htmlFor="review-status">Show</label>
            <select id="review-status" className="input" value={status} onChange={(e) => {
                      setItems(null);
                      setStatus(e.target.value);
                    }}>
              {statuses.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </div>
        </>
      }
    >
      <section role="tabpanel" aria-label={tab === 'reports' ? 'Reports' : 'Companions'}>
        {error && <Alert tone="error">{error}</Alert>}
        {!items && !error && <p className="muted center" role="status">Loading…</p>}
        {items?.length === 0 && (
          <div className="card empty">
            <span className="empty__icon"><ShieldCheck size={30} aria-hidden="true" /></span>
            <h2 className="title-md">Nothing here</h2>
            <p>{tab === 'reports' ? 'No reports in this list.' : 'No companions in this list.'}</p>
          </div>
        )}
        {items?.length > 0 && (
          <ul className="review-list">
            {tab === 'reports'
              ? items.map((r) => (
                <ReportCard key={r.id} report={r}
                            onReviewed={(done) => setItems((list) => list.filter((x) => x.id !== done.id))} />
              ))
              : items.map((a) => <ApplicationCard key={a.id} application={a} onDecided={reload} />)}
          </ul>
        )}
      </section>
    </SplitPage>
  );
}

export default Admin;
