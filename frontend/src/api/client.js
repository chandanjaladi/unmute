// Small wrapper around fetch for the Unmute API.
//
// Auth is a server session cookie (HttpOnly, so JavaScript never sees it). Requests that
// change something must also carry the CSRF token: the server puts it in the readable
// XSRF-TOKEN cookie and expects it back in the X-XSRF-TOKEN header.

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';

function readCookie(name) {
  const prefix = `${name}=`;
  const match = document.cookie.split('; ').find((c) => c.startsWith(prefix));
  return match ? decodeURIComponent(match.slice(prefix.length)) : null;
}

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

function fallbackMessage(status) {
  if (status === 401) return 'Please log in.';
  if (status === 403) return "You don't have access to that.";
  if (status >= 500) return 'Something went wrong on the server. Please try again.';
  return 'Request failed. Please try again.';
}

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

export const api = {
  get: (path) => request('GET', path),
  post: (path, body) => request('POST', path, body),
  put: (path, body) => request('PUT', path, body),
};
