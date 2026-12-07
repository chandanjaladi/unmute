import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { History as HistoryIcon } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import ReportDialog from '../components/ReportDialog';
import SplitPage from '../components/SplitPage';
import { useSession } from '../session/SessionContext';
import { formatCents, formatSpan } from '../session/options';

const dateFormat = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short' });
const timeFormat = new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' });

/**
 * Whole minutes a session ran. One that was never ended counts until its time ran out.
 *
 * @param {{connectedAt: string | null, endedAt: string | null, minutes: number}} session - The session.
 * @returns {number} Whole minutes; 0 if no companion joined.
 */
function minutesTalked({ connectedAt, endedAt, minutes }) {
  if (!connectedAt) return 0;
  const start = Date.parse(connectedAt);
  const end = endedAt ? Date.parse(endedAt) : Math.min(Date.now(), start + minutes * 60_000);
  return Math.max(0, Math.floor((end - start) / 60_000));
}

/**
 * The money column of a History row: what a talker paid ("Free" and "Not charged" included), or
 * what a companion earned.
 *
 * @param {object} props
 * @param {import('../session/live').SessionView} props.item - The session.
 * @returns {import('react').ReactElement | null} The amount, or nothing for a companion's unfinished session.
 */
function Cost({ item }) {
  if (item.role === 'companion') {
    if (item.status !== 'ended') return null;
    return (
      <>
        <strong>+{formatCents(item.earningsCents ?? 0)}</strong>
        <span>earned</span>
      </>
    );
  }
  if (item.status === 'cancelled') return <span>Not charged</span>;
  if (item.refunded) {
    return (
      <>
        <strong>Free</strong>
        <span>ended early</span>
      </>
    );
  }
  return <strong>{formatCents(item.amountCents)}</strong>;
}

/**
 * One past session: when, which language, with whom, how long, and what it cost or earned. Talkers
 * also get "Talk to them again", with a dot showing whether that companion is online.
 *
 * @param {object} props
 * @param {import('../session/live').SessionView} props.item - The session.
 * @param {(item: import('../session/live').SessionView) => void} props.onTalkAgain - Called when "Talk to them again" is pressed.
 * @returns {import('react').ReactElement} The row.
 */
function SessionRow({ item, onTalkAgain }) {
  const [reporting, setReporting] = useState(false);
  const when = new Date(item.requestedAt);
  const talked = minutesTalked(item);
  const asTalker = item.role === 'talker';
  const name = asTalker ? item.companion?.name : item.displayName || 'Anonymous';

  let detail;
  if (item.status === 'cancelled') detail = 'Cancelled before anyone joined';
  else if (item.status === 'waiting') detail = 'Waiting for a companion';
  else detail = `${talked < 1 ? 'Under 1' : talked} of ${item.minutes} min`;

  return (
    <li className="history-item">
      <div className="history-item__when">
        <strong>{dateFormat.format(when)}</strong>
        <span>{timeFormat.format(when)}</span>
      </div>
      <div className="history-item__what">
        <strong>
          {item.language}
          {name && <span className="history-item__who"> · {asTalker ? `with ${name}` : `listened to ${name}`}</span>}
        </strong>
        <span>{detail}</span>
        {asTalker && item.status === 'ended' && item.companion && (
          <button type="button" className="again-link" onClick={() => onTalkAgain(item)}>
            <span className={`presence${item.companion.online ? ' presence--on' : ''}`} aria-hidden="true" />
            Talk to {item.companion.name} again
            <span className="sr-only">{item.companion.online ? ' (online now)' : ' (away)'}</span>
          </button>
        )}
        {item.status === 'ended' && item.connectedAt && (
          <button type="button" className="report-link" aria-label={`Report ${name} from this session`}
                  onClick={() => setReporting(true)}>
            Report
          </button>
        )}
        {reporting && <ReportDialog sessionId={item.id} name={name} onClose={() => setReporting(false)} />}
      </div>
      <div className="history-item__cost">
        <Cost item={item} />
      </div>
    </li>
  );
}

/**
 * The totals beside the History list: sessions, time together, and how many different people.
 *
 * @param {object} props
 * @param {import('../session/live').SessionView[]} props.items - Every session in the history.
 * @param {boolean} props.asListener - True for a companion's totals ("Time listening", "People heard").
 * @returns {import('react').ReactElement} The totals.
 */
function Stats({ items, asListener }) {
  const held = items.filter((i) => i.status === 'ended');
  const minutes = held.reduce((sum, i) => sum + minutesTalked(i), 0);
  const people = new Set(
    held.map((i) => (asListener ? i.displayName || `anonymous-${i.id}` : i.companion?.id)).filter(Boolean),
  ).size;
  const rows = [
    ['Sessions', held.length],
    [asListener ? 'Time listening' : 'Time talking', minutes ? formatSpan(minutes * 60) : held.length ? 'Under a minute' : 'None yet'],
    [asListener ? 'People heard' : 'Companions', people],
  ];
  return (
    <dl className="stats">
      {rows.map(([label, value]) => (
        <div key={label} className="stats__item">
          <dt>{label}</dt>
          <dd>{value}</dd>
        </div>
      ))}
    </dl>
  );
}

/**
 * Your past sessions, newest first: ones you talked in, or, for companions, ones you listened to.
 * A summary of totals sits beside the list.
 *
 * @returns {import('react').ReactElement} The history page.
 */
function History() {
  const { user } = useAuth();
  const { session, choose, askFor } = useSession();
  const navigate = useNavigate();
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

  /**
   * Starts a new booking in the same language that asks for the same companion, and goes to Home.
   *
   * @param {import('../session/live').SessionView} item - The past session.
   */
  const talkAgain = (item) => {
    choose(item.language, session.duration);
    askFor({ id: item.companion.id, name: item.companion.name });
    navigate('/');
  };

  const asListener = user.role === 'listener';
  const heading = (
    <header className="page-head page-head--start">
      <h1>History</h1>
      <p>
        {!items?.length
          ? asListener ? 'Sessions you listen to are kept here.' : 'Sessions you finish are kept here.'
          : items.length === 1 ? '1 session' : `${items.length} sessions`}
      </p>
    </header>
  );

  let main;
  if (error) main = <Alert tone="error">{error}</Alert>;
  else if (!items) main = <p className="muted center" role="status">Loading your sessions…</p>;
  else if (items.length === 0) {
    main = (
      <div className="card empty">
        <span className="empty__icon"><HistoryIcon size={30} aria-hidden="true" /></span>
        <h2 className="title-md">No sessions yet</h2>
        {asListener ? (
          <>
            <p>Sessions you listen to show up here.</p>
            <Link to="/listen" className="btn btn--primary empty__action">Go to Listen</Link>
          </>
        ) : (
          <>
            <p>When you finish a session, it shows up here with how long you talked.</p>
            <Link to="/" className="btn btn--primary empty__action">Start a session</Link>
          </>
        )}
      </div>
    );
  } else {
    main = (
      <ul className="history">
        {items.map((item) => <SessionRow key={item.id} item={item} onTalkAgain={talkAgain} />)}
      </ul>
    );
  }

  return (
    <SplitPage
      variant="history"
      aside={
        <>
          {heading}
          {items?.length > 0 && <Stats items={items} asListener={asListener} />}
        </>
      }
    >
      {main}
    </SplitPage>
  );
}

export default History;
