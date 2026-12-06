import { api } from '../api/client';
import { clockOffset } from '../hooks/usePolling';

export const CLOSED = ['ended', 'cancelled'];

/** Loads a session and notes how far the server's clock is ahead of this device's. */
export async function loadSession(id) {
  const view = await api.get(`/api/sessions/${id}`);
  return { ...view, offset: clockOffset(view) };
}
