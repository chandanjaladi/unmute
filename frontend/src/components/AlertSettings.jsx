import { useEffect, useState } from 'react';
import { BellRing, Mail } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { disablePush, enablePush, pushEnabled, pushSupported } from '../alerts/push';
import Alert from './Alert';

/**
 * A companion's alert settings: push alerts in this browser, and emails, for when someone asks for them
 * by name while they're away.
 *
 * @returns {import('react').ReactElement} The settings card.
 */
export default function AlertSettings() {
  const { user, refresh } = useAuth();
  const [push, setPush] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let cancelled = false;
    pushEnabled().then((on) => !cancelled && setPush(on));
    return () => {
      cancelled = true;
    };
  }, []);

  /**
   * Runs a change, showing why if it fails.
   *
   * @param {() => Promise<void>} change - The change.
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const run = async (change) => {
    setError('');
    setBusy(true);
    try {
      await change();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  /**
   * Turns push alerts in this browser on or off.
   *
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const togglePush = () => run(async () => {
    if (push) await disablePush();
    else await enablePush();
    setPush(!push);
  });

  /**
   * Turns email alerts on or off.
   *
   * @returns {Promise<void>} Resolves once done or failed.
   */
  const toggleEmail = () => run(async () => {
    await api.put('/api/listener/email-alerts', { emailAlerts: !user.emailAlerts });
    await refresh();
  });

  return (
    <section className="card stack" aria-labelledby="alerts-heading">
      <h2 className="card__title" id="alerts-heading">When someone asks for you</h2>
      <p className="muted">Get told when a person you talked with asks for you while you're away.</p>
      {error && <Alert tone="error">{error}</Alert>}
      {pushSupported() ? (
        <button type="button" role="switch" aria-checked={push} className="switch" disabled={busy} onClick={togglePush}>
          <span className="switch__track" aria-hidden="true"><span className="switch__thumb" /></span>
          <span className="switch__text">
            <strong><BellRing size={15} aria-hidden="true" /> Alerts in this browser</strong>
            <span>Even when Unmute is closed.</span>
          </span>
        </button>
      ) : (
        <p className="muted">This browser can't show alerts.</p>
      )}
      <button type="button" role="switch" aria-checked={user.emailAlerts} className="switch" disabled={busy}
              onClick={toggleEmail}>
        <span className="switch__track" aria-hidden="true"><span className="switch__thumb" /></span>
        <span className="switch__text">
          <strong><Mail size={15} aria-hidden="true" /> Email me</strong>
          <span>At {user.email}.</span>
        </span>
      </button>
    </section>
  );
}
