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
 * Turns on push alerts in this browser: asks permission, subscribes with the app's key, and tells the server.
 *
 * @returns {Promise<void>} Resolves once on.
 * @throws {Error} If the browser can't, or the person said no.
 */
export async function enablePush() {
  if (!pushSupported()) throw new Error('This browser can’t show alerts.');
  const permission = await Notification.requestPermission();
  if (permission !== 'granted') {
    throw new Error('Alerts are blocked for this site. You can allow them in your browser’s site settings.');
  }
  const registration = await navigator.serviceWorker.register('/sw.js');
  await navigator.serviceWorker.ready;
  const { publicKey } = await api.get('/api/push/key');
  const subscription = (await registration.pushManager.getSubscription())
    ?? await registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: base64UrlToBytes(publicKey) });
  await api.post('/api/push/subscriptions', subscription.toJSON());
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
