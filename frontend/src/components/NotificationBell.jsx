import { useEffect, useId, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bell } from 'lucide-react';
import { api } from '../api/client';
import { POLL_MS, usePolling } from '../hooks/usePolling';
import { formatCents } from '../session/options';

/**
 * Whether this browser can show desktop notifications at all.
 *
 * @returns {boolean} True if the Notification API exists.
 */
const canAlert = () => typeof window !== 'undefined' && 'Notification' in window;

/**
 * How long ago something happened, in short words.
 *
 * @param {string} iso - When it happened (ISO time).
 * @returns {string} Such as "just now", "5 min ago", "2 h ago" or "3 d ago".
 */
function ago(iso) {
  const minutes = Math.max(0, Math.round((Date.now() - Date.parse(iso)) / 60_000));
  if (minutes < 1) return 'just now';
  if (minutes < 60) return `${minutes} min ago`;
  const hours = Math.round(minutes / 60);
  return hours < 24 ? `${hours} h ago` : `${Math.round(hours / 24)} d ago`;
}

/**
 * The headline for a notification.
 *
 * @param {{talkerName: string | null}} n - The notification.
 * @returns {string} Such as "Asha asked for you", or "Someone asked for you" when anonymous.
 */
const title = (n) => `${n.talkerName || 'Someone'} asked for you`;

/**
 * The bell in the top bar, for companions: people who asked for them by name while they were away.
 * Checks every few seconds on any page and shows an unread count. Opening it marks everything read.
 * With desktop alerts on, a new request also pops up outside the browser while any Unmute tab is open.
 *
 * @returns {import('react').ReactElement} The bell button and, when open, its panel.
 */
export default function NotificationBell() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [permission, setPermission] = useState(() => (canAlert() ? Notification.permission : 'unsupported'));
  const seen = useRef(null); // ids already known, so only new ones raise a desktop alert
  const rootRef = useRef(null);
  const panelId = useId();

  const { data, setData } = usePolling(() => api.get('/api/notifications'), { ms: POLL_MS * 5 });
  const items = data ?? [];
  const unread = items.filter((n) => !n.read).length;

  // Desktop alerts for requests that arrive while the app is open.
  useEffect(() => {
    if (!data) return;
    const known = seen.current;
    seen.current = new Set(data.map((n) => n.id));
    if (!known || permission !== 'granted') return;
    data
      .filter((n) => !known.has(n.id) && !n.read && n.stillWaiting)
      .forEach((n) => {
        const alert = new Notification(title(n), {
          body: `${n.language} · ${n.minutes} min · you'd earn ${formatCents(n.earningsCents)}`,
          tag: `unmute-${n.id}`,
        });
        alert.onclick = () => {
          window.focus();
          navigate('/listen');
        };
      });
  }, [data, permission, navigate]);

  useEffect(() => {
    if (!open) return undefined;
    /**
     * Closes the panel when someone clicks or taps outside it.
     *
     * @param {PointerEvent} e - The click or tap.
     */
    const onPointerDown = (e) => {
      if (!rootRef.current?.contains(e.target)) setOpen(false);
    };
    document.addEventListener('pointerdown', onPointerDown);
    return () => document.removeEventListener('pointerdown', onPointerDown);
  }, [open]);

  /**
   * Opens or closes the panel. Opening it marks every notification read, here and on the server.
   */
  const toggle = () => {
    const next = !open;
    setOpen(next);
    if (next && unread) {
      api.post('/api/notifications/read').catch(() => {});
      setData(items.map((n) => ({ ...n, read: true })));
    }
  };

  /**
   * Asks the browser for permission to show desktop alerts.
   *
   * @returns {Promise<void>} Resolves once the person has answered.
   */
  const enableAlerts = async () => setPermission(await Notification.requestPermission());

  /**
   * Closes the panel and goes to the Listen page, where the waiting request is.
   */
  const go = () => {
    setOpen(false);
    navigate('/listen');
  };

  return (
    <span className="bell" ref={rootRef}>
      <button type="button" className="nav-link bell__button" aria-expanded={open} aria-controls={panelId}
              aria-label={unread ? `Notifications, ${unread} new` : 'Notifications'} onClick={toggle}>
        <Bell size={18} aria-hidden="true" />
        {unread > 0 && <span className="bell__badge" aria-hidden="true">{unread}</span>}
      </button>

      {open && (
        <div id={panelId} className="bell__panel" role="dialog" aria-label="Notifications"
             onKeyDown={(e) => e.key === 'Escape' && setOpen(false)}>
          <h2 className="bell__title">Notifications</h2>
          {items.length === 0 ? (
            <p className="muted">Nothing yet. When someone asks for you while you're away, you'll see it here.</p>
          ) : (
            <ul className="bell__list">
              {items.map((n) => (
                <li key={n.id} className={`bell__item${n.stillWaiting ? ' bell__item--live' : ''}`}>
                  <strong>{title(n)}</strong>
                  <span>
                    {n.language} · {n.minutes} min · you'd earn {formatCents(n.earningsCents)} · {ago(n.createdAt)}
                  </span>
                  {n.stillWaiting ? (
                    <button type="button" className="btn btn--primary btn--sm" onClick={go}>
                      They're waiting: go to Listen
                    </button>
                  ) : (
                    <span className="bell__gone">No longer waiting</span>
                  )}
                </li>
              ))}
            </ul>
          )}
          {permission === 'default' && (
            <button type="button" className="btn btn--secondary btn--sm btn--block" onClick={enableAlerts}>
              Turn on desktop alerts
            </button>
          )}
          {permission === 'denied' && (
            <p className="muted">Desktop alerts are blocked for this site in your browser settings.</p>
          )}
        </div>
      )}
    </span>
  );
}
