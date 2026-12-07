import { useEffect, useId, useRef, useState } from 'react';
import { enablePush, pushEnabled, pushSupported } from '../alerts/push';
import { useNavigate } from 'react-router-dom';
import { Bell } from 'lucide-react';
import { api } from '../api/client';
import { POLL_MS, usePolling } from '../hooks/usePolling';
import { formatCents } from '../session/options';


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
 * It also offers to turn on push alerts, which reach the companion even when no Unmute tab is open.
 *
 * @returns {import('react').ReactElement} The bell button and, when open, its panel.
 */
export default function NotificationBell() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [alertsOn, setAlertsOn] = useState(false);
  const [alertsError, setAlertsError] = useState('');
  const rootRef = useRef(null);
  const panelId = useId();

  const { data, setData } = usePolling(() => api.get('/api/notifications'), { ms: POLL_MS * 5 });
  const items = data ?? [];
  const unread = items.filter((n) => !n.read).length;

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
   * Turns on push alerts in this browser, so requests reach the companion even when Unmute is closed.
   *
   * @returns {Promise<void>} Resolves once on, or once the reason it couldn't is shown.
   */
  const enableAlerts = async () => {
    setAlertsError('');
    try {
      await enablePush();
      setAlertsOn(true);
    } catch (err) {
      setAlertsError(err.message);
    }
  };

  useEffect(() => {
    let cancelled = false;
    pushEnabled().then((on) => !cancelled && setAlertsOn(on));
    return () => {
      cancelled = true;
    };
  }, [open]);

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
          {alertsError && <p className="muted" role="alert">{alertsError}</p>}
          {pushSupported() && !alertsOn && (
            <button type="button" className="btn btn--secondary btn--sm btn--block" onClick={enableAlerts}>
              Alert me even when Unmute is closed
            </button>
          )}
          {alertsOn && <p className="muted">Alerts are on in this browser.</p>}
        </div>
      )}
    </span>
  );
}
