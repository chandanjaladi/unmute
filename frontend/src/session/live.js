import { api } from '../api/client';
import { clockOffset } from '../hooks/usePolling';

/**
 * A session as one of its two people sees it, as the API returns it (see SessionView in the backend).
 *
 * @typedef {object} SessionView
 * @property {number} id - The session id.
 * @property {'waiting' | 'active' | 'ended' | 'cancelled'} status - Where the session is.
 * @property {'talker' | 'companion'} role - The viewer's side.
 * @property {string} language - The session's language.
 * @property {number} minutes - Minutes booked, including accepted extra time.
 * @property {number} bookedMinutes - Minutes booked at checkout.
 * @property {string | null} displayName - The name the talker shared, or null for anonymous.
 * @property {string} requestedAt - When it was booked (ISO time).
 * @property {string | null} connectedAt - When a companion joined (ISO time), or null while waiting.
 * @property {string | null} endedAt - When it ended (ISO time), or null while open.
 * @property {'talker' | 'companion' | 'time' | null} endedBy - Who ended it.
 * @property {number} amountCents - What it costs the talker.
 * @property {boolean} refunded - True when nothing is charged.
 * @property {number} freeSeconds - How long the free window is.
 * @property {{id: number, name: string, online: boolean} | null} [companion] - Talker only: who joined.
 * @property {{id: number, name: string, online: boolean} | null} [requestedCompanion] - Talker only: who was asked for.
 * @property {boolean} [requestDeclined] - Talker only: whether that companion said no.
 * @property {number | null} pendingExtension - Extra minutes waiting for the companion's answer.
 * @property {{minutes: number, accepted: boolean} | null} lastExtension - The latest answer about extra time.
 * @property {number | null} [earningsCents] - Companion only: what the session pays them.
 * @property {number | null} [pendingEarningsCents] - Companion only: what saying yes would add.
 * @property {string} serverNow - The server's clock when it answered (ISO time).
 * @property {number} [offset] - Added here: milliseconds the server's clock is ahead of this device's.
 */

/** The statuses after which a session can't change any more. */
export const CLOSED = ['ended', 'cancelled'];

/**
 * Loads a session and notes how far the server's clock is ahead of this device's, so countdowns
 * follow the server.
 *
 * @param {number | string} id - The session id.
 * @returns {Promise<SessionView>} The session, with `offset` added.
 */
export async function loadSession(id) {
  const view = await api.get(`/api/sessions/${id}`);
  return { ...view, offset: clockOffset(view) };
}
