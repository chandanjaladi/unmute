// Small wrapper around fetch for the Unmute API.
//
// Auth is a server session cookie (HttpOnly, so JavaScript never sees it). Requests that
// change something must also carry the CSRF token: the server puts it in the readable
// XSRF-TOKEN cookie and expects it back in the X-XSRF-TOKEN header.

/** An API call that failed, with the HTTP status and a message fit to show the person. */
export class ApiError extends Error {
  /**
   * Creates the error.
   *
   * @param {number} status - The HTTP status, or 0 when the server couldn't be reached.
   * @param {string} message - What went wrong, written to be shown as is.
   */
  constructor(status, message) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';

/**
 * Reads one cookie this page can see.
 *
 * @param {string} name - The cookie's name.
 * @returns {string | null} Its decoded value, or null if it isn't set.
 */
function readCookie(name) {
  const prefix = `${name}=`;
  const match = document.cookie.split('; ').find((c) => c.startsWith(prefix));
  return match ? decodeURIComponent(match.slice(prefix.length)) : null;
}

/**
 * The CSRF token to send with a request that changes something. If the cookie isn't set yet,
 * asks the server for one first.
 *
 * @returns {Promise<string>} The token.
 * @throws {ApiError} If the server can't be reached.
 */
async function csrfToken() {
  let token = readCookie(CSRF_COOKIE);
  if (!token) {
    // Any API response sets the cookie; this endpoint exists just for that.
    await fetch('/api/auth/csrf', { credentials: 'same-origin' });
    token = readCookie(CSRF_COOKIE);
  }
  if (!token) {
    throw new ApiError(0, 'Could not reach the server. Is the backend running?');
  }
  return token;
}

/**
 * A plain message for a failed request whose response had none of its own.
 *
 * @param {number} status - The HTTP status.
 * @returns {string} The message.
 */
function fallbackMessage(status) {
  if (status === 401) return 'Please log in.';
  if (status === 403) return "You don't have access to that.";
  if (status >= 500) return 'Something went wrong on the server. Please try again.';
  return 'Request failed. Please try again.';
}

/**
 * Calls the API: sends JSON, adds the CSRF token to anything that isn't a GET, and turns
 * failures into an {@link ApiError}.
 *
 * @param {'GET' | 'POST' | 'PUT'} method - The HTTP method.
 * @param {string} path - The API path, such as `/api/sessions`.
 * @param {object} [body] - What to send as JSON; leave out for no body.
 * @returns {Promise<any>} The parsed JSON response, or null for 204 No Content.
 * @throws {ApiError} If the server can't be reached or answers with an error.
 */
async function request(method, path, body) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (method !== 'GET') headers[CSRF_HEADER] = await csrfToken();

  let res;
  try {
    res = await fetch(path, {
      method,
      headers,
      credentials: 'same-origin',
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, 'Could not reach the server. Is the backend running?');
  }

  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) throw new ApiError(res.status, data?.message || fallbackMessage(res.status));
  return data;
}

/** The API, one function per HTTP method. Each returns the parsed response or throws an {@link ApiError}. */
export const api = {
  /**
   * Reads something.
   *
   * @param {string} path - The API path.
   * @returns {Promise<any>} The parsed response.
   */
  get: (path) => request('GET', path),
  /**
   * Creates or does something.
   *
   * @param {string} path - The API path.
   * @param {object} [body] - What to send.
   * @returns {Promise<any>} The parsed response, or null for 204.
   */
  post: (path, body) => request('POST', path, body),
  /**
   * Replaces or updates something.
   *
   * @param {string} path - The API path.
   * @param {object} [body] - What to send.
   * @returns {Promise<any>} The parsed response, or null for 204.
   */
  put: (path, body) => request('PUT', path, body),
};
