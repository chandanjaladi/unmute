import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { History as HistoryIcon } from 'lucide-react';
import { api } from '../api/client';
import Alert from '../components/Alert';
import { formatCents } from '../session/options';

const dateFormat = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short' });
const timeFormat = new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' });

function minutesTalked({ startedAt, endedAt, minutes }) {
  const start = Date.parse(startedAt);
  // Never ended (tab closed, say): it ran until its time was up.
  const end = endedAt ? Date.parse(endedAt) : Math.min(Date.now(), start + minutes * 60_000);
  return Math.max(0, Math.round((end - start) / 60_000));
}

function SessionRow({ item }) {
  const started = new Date(item.startedAt);
  const talked = minutesTalked(item);
  return (
    <li className="history-item">
      <div className="history-item__when">
        <strong>{dateFormat.format(started)}</strong>
        <span>{timeFormat.format(started)}</span>
      </div>
      <div className="history-item__what">
        <strong>{item.language}</strong>
        <span>
          {talked < 1 ? 'Under 1' : talked} of {item.minutes} min
          {item.displayName ? ` · as ${item.displayName}` : ' · anonymous'}
        </span>
      </div>
      <div className="history-item__cost">
        {item.refunded ? (
          <>
            <strong>Free</strong>
            <span>ended early</span>
          </>
        ) : (
          <strong>{formatCents(item.amountCents)}</strong>
        )}
      </div>
    </li>
  );
}

// Your past sessions, newest first.
function History() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    api
      .get('/api/sessions')
      .then((data) => !cancelled && setItems(data))
      .catch((err) => !cancelled && setError(err.message));
    return () => {
      cancelled = true;
    };
  }, []);

  if (error) return <Alert tone="error">{error}</Alert>;
  if (!items) return <p className="muted center" role="status">Loading your sessions…</p>;

  if (items.length === 0) {
    return (
      <div className="card empty">
        <span className="empty__icon"><HistoryIcon size={30} aria-hidden="true" /></span>
        <h1 className="title-md">No sessions yet</h1>
        <p>When you finish a session, it shows up here with how long you talked.</p>
        <Link to="/" className="btn btn--primary empty__action">Start a session</Link>
      </div>
    );
  }

  return (
    <div className="wide wide--md">
      <header className="page-head page-head--start">
        <h1>History</h1>
        <p>{items.length === 1 ? '1 session' : `${items.length} sessions`}</p>
      </header>
      <ul className="history">
        {items.map((item) => <SessionRow key={item.id} item={item} />)}
      </ul>
    </div>
  );
}

export default History;
