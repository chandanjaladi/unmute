import { api } from '../api/client';

// Push alerts: lets the app reach a companion even when no Unmute tab is open. The browser's push
// service delivers them; public/sw.js shows them.

/**
 * Whether this browser can receive push alerts at all.
 *
 * @returns {boolean} True if service workers, push and notifications are all available.
 */
export function pushSupported() {
  return typeof window !== 'undefined' && 'serviceWorker' in navigator && 'PushManager' in window
    && 'Notification' in window;
}

/**
 * Turns base64url (as the server gives the app's public key) into bytes, as the browser wants it.
 *
 * @param {string} text - Base64url text.
 * @returns {Uint8Array} The bytes.
 */
function base64UrlToBytes(text) {
  const padded = (text + '='.repeat((4 - (text.length % 4)) % 4)).replace(/-/g, '+').replace(/_/g, '/');
  return Uint8Array.from(atob(padded), (c) => c.charCodeAt(0));
}

/**
 * This browser's current push subscription for the app, if any.
 *
 * @returns {Promise<PushSubscription | null>} The subscription, or null.
 */
async function currentSubscription() {
  const registration = await navigator.serviceWorker.getRegistration('/');
  return registration ? registration.pushManager.getSubscription() : null;
}

/**
 * Whether push alerts are on in this browser.
 *
 * @returns {Promise<boolean>} True if permission is granted and the browser is subscribed.
 */
export async function pushEnabled() {
  if (!pushSupported() || Notification.permission !== 'granted') return false;
  return Boolean(await currentSubscription());
}

/**
 * Whether this site has been blocked from showing notifications. Once blocked, the browser won't ask
 * again: only the person can lift it, in the site's settings.
 *
 * @returns {boolean} True if blocked.
 */
export function pushBlocked() {
  return pushSupported() && Notification.permission === 'denied';
}

/**
 * Calls back whenever the notification permission changes (for example, the person unblocks the site
 * in the browser's settings), where the browser can report that.
 *
 * @param {() => void} onChange - Called after each change.
 * @returns {() => void} Stops listening.
 */
export function watchPushPermission(onChange) {
  let status = null;
  let stopped = false;
  navigator.permissions?.query({ name: 'notifications' })
    .then((s) => {
      if (stopped) return;
      status = s;
      status.addEventListener('change', onChange);
    })
    .catch(() => {});
  return () => {
    stopped = true;
    status?.removeEventListener('change', onChange);
  };
}

/**
 * Turns on push alerts in this browser: asks permission, subscribes with the app's key, and tells the server.
 *
 * @returns {Promise<void>} Resolves once on.
 * @throws {Error} If the browser can't, the site is blocked, or the person closed the prompt.
 */
export async function enablePush() {
  if (!pushSupported()) throw new Error('This browser can’t show alerts.');
  const permission = await Notification.requestPermission();
  if (permission === 'denied') {
    throw new Error('Your browser is blocking alerts from Unmute. To allow them, click the icon at the left '
      + 'of the address bar, set Notifications to Allow, then switch this on again.');
  }
  if (permission !== 'granted') {
    throw new Error('Alerts weren’t allowed. Switch this on again and choose Allow when your browser asks.');
  }
  const registration = await navigator.serviceWorker.register('/sw.js');
  await navigator.serviceWorker.ready;
  const { publicKey } = await api.get('/api/push/key');
  const key = base64UrlToBytes(publicKey);
  let subscription = await registration.pushManager.getSubscription();
  // A subscription made with an older key (say, after the database was reset) can't receive
  // this server's alerts, so replace it.
  if (subscription && !sameBytes(subscription.options?.applicationServerKey, key)) {
    await subscription.unsubscribe();
    subscription = null;
  }
  if (!subscription) {
    try {
      subscription = await registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: key });
    } catch (err) {
      throw new Error(subscribeFailure(err), { cause: err });
    }
  }
  await api.post('/api/push/subscriptions', subscription.toJSON());
}

/**
 * Whether a subscription's key matches the given bytes. A browser that doesn't report the key counts
 * as a match, so its subscription is kept.
 *
 * @param {ArrayBuffer | null | undefined} buffer - The subscription's key, as the browser reports it.
 * @param {Uint8Array} bytes - The server's key.
 * @returns {boolean} True if they match or the key isn't known.
 */
function sameBytes(buffer, bytes) {
  if (!buffer) return true;
  const a = new Uint8Array(buffer);
  return a.length === bytes.length && a.every((b, i) => b === bytes[i]);
}

/**
 * What to tell the person when the browser can't subscribe to push.
 *
 * @param {unknown} err - What subscribe() threw.
 * @returns {string} A message they can act on.
 */
function subscribeFailure(err) {
  // Chromium-based browsers throw AbortError ("Registration failed - push service error") when they
  // can't reach their own push service: Brave with Google push turned off, browsers built without it,
  // or a network that blocks it. Nothing on Unmute's side can fix that.
  if (err?.name === 'AbortError' || /push service/i.test(err?.message ?? '')) {
    return 'This browser couldn’t reach its alert service, so it can’t get alerts right now. In Brave, turn on '
      + '“Use Google services for push messaging” in Settings › Privacy and security. Or use Chrome, Edge or '
      + 'Firefox, or switch on Email me below.';
  }
  return 'This browser couldn’t turn on alerts. Try again, or switch on Email me below.';
}

/**
 * Turns off push alerts in this browser, here and on the server.
 *
 * @returns {Promise<void>} Resolves once off.
 */
export async function disablePush() {
  if (!pushSupported()) return;
  const subscription = await currentSubscription();
  if (!subscription) return;
  await api.post('/api/push/subscriptions/remove', { endpoint: subscription.endpoint }).catch(() => {});
  await subscription.unsubscribe();
}
