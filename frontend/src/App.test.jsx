import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import axe from 'axe-core';
import App from './App';

/**
 * A stand-in for a fetch response.
 *
 * @param {number} status - The HTTP status.
 * @param {any} [body] - The JSON body; leave out for a response whose json() fails, like 204.
 * @returns {Promise<{status: number, ok: boolean, json: () => Promise<any>}>} The response.
 */
function jsonResponse(status, body) {
  return Promise.resolve({
    status,
    ok: status >= 200 && status < 300,
    /**
     * Reads the body.
     *
     * @returns {Promise<any>} The body, or a rejection when there is none.
     */
    json: () => (body === undefined ? Promise.reject(new Error('no body')) : Promise.resolve(body)),
  });
}

const alice = { id: 1, name: 'Alice Rao', email: 'alice@example.test', username: 'alice', role: 'speaker' };

/**
 * Points the fake fetch at a set of routes. Anything not listed answers 401, so tests are logged out
 * unless they say otherwise.
 *
 * @param {Object<string, (options: RequestInit) => Promise<any>>} [routes] - Handlers by exact URL; each
 *   gets the fetch options (method, body) and returns a response from {@link jsonResponse}.
 */
function mockApi(routes = {}) {
  fetch.mockImplementation((url, options = {}) => routes[url]?.(options) ?? jsonResponse(401));
}

/**
 * Renders the app at an address.
 *
 * @param {string} path - The address, such as '/help'.
 * @param {{showIntro?: boolean}} [props] - Props for App; the intro is off unless a test turns it on.
 * @returns {import('@testing-library/react').RenderResult} The rendered app.
 */
function renderAt(path, props = { showIntro: false }) {
  window.history.pushState({}, '', path);
  return render(<App {...props} />);
}

beforeEach(() => {
  sessionStorage.clear();
  localStorage.clear();
  document.cookie = 'XSRF-TOKEN=test-token';
  global.fetch = vi.fn();
  mockApi();
});

describe('intro', () => {
  afterEach(() => vi.useRealTimers());

  test('plays on load and a click skips it', async () => {
    vi.useFakeTimers();
    renderAt('/', { showIntro: true });
    expect(screen.getByTestId('intro')).toBeInTheDocument();

    fireEvent.pointerDown(window);
    await act(() => vi.advanceTimersByTimeAsync(700));
    expect(screen.queryByTestId('intro')).not.toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Say it out loud.' })).toBeInTheDocument();
  });

  test('finishes on its own', async () => {
    vi.useFakeTimers();
    renderAt('/', { showIntro: true });
    await act(() => vi.advanceTimersByTimeAsync(4000));
    expect(screen.queryByTestId('intro')).not.toBeInTheDocument();
  });
});

test('top bar offers Help and Log in when logged out', async () => {
  renderAt('/');
  expect(await screen.findByRole('link', { name: 'Log in' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Help' })).toBeInTheDocument();
  expect(screen.queryByRole('link', { name: 'History' })).not.toBeInTheDocument();
});

const lena = {
  id: 3, name: 'Lena Das', email: 'lena@example.test', username: 'lena', role: 'listener',
  companionStatus: 'approved', pledged: true, emailAlerts: false,
};

/**
 * Goes through Choose and Confirm to the Join page.
 *
 * @param {string} [language='Hindi'] - The language to pick.
 * @param {number} [minutes] - The length to pick; leave out for the default.
 * @returns {Promise<void>} Resolves once the Join page shows.
 */
async function bookAndReachJoin(language = 'Hindi', minutes) {
  renderAt('/');
  await userEvent.click(await screen.findByRole('radio', { name: language }));
  if (minutes) fireEvent.change(screen.getByLabelText(/How long/), { target: { value: String(minutes) } });
  await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
  await userEvent.click(await screen.findByRole('button', { name: 'Confirm' }));
  await screen.findByRole('heading', { name: 'What should we call you?' });
}

/**
 * A tiny stand-in for the server's session 7. Tests change `state` to play the companion's part.
 *
 * @param {object} [overrides] - Fields to start the session with, over a waiting 30-minute Hindi booking.
 * @returns {{state: object, posts: Object<string, any>, routes: object}} The session's live state, the bodies
 *   of the requests made (by action: start, anyone, extend, end), and routes for {@link mockApi}.
 */
function fakeSession(overrides = {}) {
  /**
   * The current time.
   *
   * @returns {string} Now as an ISO time.
   */
  const now = () => new Date().toISOString();
  const state = {
    id: 7, status: 'waiting', role: 'talker', language: 'Hindi', minutes: 30, bookedMinutes: 30,
    displayName: null, requestedAt: now(), connectedAt: null, endedAt: null, endedBy: null,
    amountCents: 644, refunded: false, freeSeconds: 270, companion: null, requestedCompanion: null,
    requestDeclined: false, pendingExtension: null, lastExtension: null, ...overrides,
  };
  const posts = {};
  /**
   * Answers with the session as it stands, stamped with the server's time.
   *
   * @param {number} [status=200] - The HTTP status.
   * @returns {Promise<object>} The response.
   */
  const reply = (status = 200) => jsonResponse(status, { ...state, serverNow: now() });
  /**
   * Makes a route that records what was sent, lets the test's handler change the session, and
   * answers with the session.
   *
   * @param {string} name - Where to record the request body in `posts`.
   * @param {(body: any) => void} [handler] - Changes the session's state for this action.
   * @returns {(options: RequestInit) => Promise<object>} The route.
   */
  const record = (name, handler) => (options) => {
    posts[name] = options.body ? JSON.parse(options.body) : true;
    handler?.(posts[name]);
    return reply();
  };
  const routes = {
    '/api/auth/me': () => jsonResponse(200, alice),
    '/api/sessions': (options) => {
      posts.start = JSON.parse(options.body);
      return reply(201);
    },
    '/api/sessions/7': () => reply(),
    '/api/sessions/7/anyone': record('anyone', () => Object.assign(state, { requestedCompanion: null, requestDeclined: false })),
    '/api/sessions/7/extend': record('extend', ({ minutes }) => { state.pendingExtension = minutes; }),
    '/api/sessions/7/end': record('end', () => {
      Object.assign(state, state.status === 'waiting'
        ? { status: 'cancelled', refunded: true, endedAt: now() }
        : { status: 'ended', endedBy: 'talker', refunded: true, endedAt: now() });
    }),
  };
  return { state, posts, routes };
}

/**
 * Plays Lena accepting the booking: the session becomes active with her as the companion.
 *
 * @param {object} state - The fake session's state, changed in place.
 * @returns {object} The same state.
 */
const joinsLena = (state) =>
  Object.assign(state, { status: 'active', connectedAt: new Date().toISOString(), companion: { id: 3, name: 'Lena', online: true } });

test('logged-out talkers can log in or continue as a guest', async () => {
  const guest = { id: 9, name: 'Guest', email: null, username: 'guest-1a2b3c4d', role: 'speaker', guest: true };
  let guestBody;
  mockApi({
    '/api/auth/guest': (options) => {
      guestBody = JSON.parse(options.body);
      return jsonResponse(201, guest);
    },
  });
  await bookAndReachJoin();
  expect(within(screen.getByRole('main')).getByRole('link', { name: 'Log in' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Create one' })).toHaveAttribute('href', '/signup');
  expect(screen.getByText(/By continuing as a guest/)).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Join session' })).not.toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: 'Continue as a guest' }));
  expect(guestBody).toEqual({ acceptTerms: true });
  expect(await screen.findByRole('button', { name: 'Join session' })).toBeInTheDocument();
});

test('the name you share may only contain letters', async () => {
  const server = fakeSession();
  mockApi(server.routes);
  await bookAndReachJoin();
  const input = screen.getByLabelText('Your name');

  await userEvent.type(input, 'R2D2');
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
  expect(input).toHaveAttribute('aria-invalid', 'true');
  expect(screen.getByText(/Use letters only/)).toBeInTheDocument();
  expect(server.posts.start).toBeUndefined();

  await userEvent.clear(input);
  await userEvent.type(input, '  Asha   Rao ');
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
  expect(await screen.findByRole('heading', { name: 'Finding a companion…' })).toBeInTheDocument();
  expect(server.posts.start).toEqual({ language: 'Hindi', minutes: 30, displayName: 'Asha Rao', companionId: null });
});

test('a session waits for a companion, and more time waits for their yes', async () => {
  const server = fakeSession();
  mockApi(server.routes);
  await bookAndReachJoin();
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));

  // Waiting: no clock running yet, and cancelling is free.
  expect(await screen.findByRole('heading', { name: 'Finding a companion…' })).toBeInTheDocument();
  expect(screen.getByText(/Cancelling now is free/)).toBeInTheDocument();

  // Lena accepts: the timer starts.
  joinsLena(server.state);
  expect(await screen.findByRole('heading', { name: "You're in session" })).toBeInTheDocument();
  expect(screen.getByText('With Lena · Hindi')).toBeInTheDocument();
  expect(screen.getByRole('timer')).toHaveTextContent(/^(30:00|29:59)$/);
  expect(screen.getByText(/End in the next/)).toHaveTextContent(/4:(30|29)/);

  // Asking for more time doesn't add it yet.
  await userEvent.click(screen.getByRole('button', { name: 'Add time' }));
  expect(screen.getByText(/only charged if they say yes/)).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: /\+10 min/ }));
  expect(await screen.findByText(/Waiting for Lena to accept/)).toHaveTextContent('+10 min');
  expect(screen.getByRole('timer')).toHaveTextContent(/^(30:00|29:59|29:58)$/);
  expect(screen.queryByRole('button', { name: 'Add time' })).not.toBeInTheDocument();

  // Lena says yes.
  Object.assign(server.state, { minutes: 40, pendingExtension: null, lastExtension: { minutes: 10, accepted: true } });
  expect(await screen.findByText('Lena said yes. 10 minutes added.')).toBeInTheDocument();
  expect(screen.getByRole('timer')).toHaveTextContent(/^(40:00|39:59|39:58)$/);

  // Ending early: free, and you can ask for Lena next time.
  await userEvent.click(screen.getByRole('button', { name: 'End session' }));
  await userEvent.click(screen.getByRole('button', { name: 'End now' }));
  expect(await screen.findByRole('heading', { name: 'Thank you for talking' })).toBeInTheDocument();
  expect(screen.getByText(/less than 15% of the 30 minutes you booked/)).toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: 'Talk to Lena again' }));
  expect(await screen.findByText('Talking with Lena again')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
  expect(await screen.findByText('Lena')).toBeInTheDocument(); // on the Confirm summary
  await userEvent.click(screen.getByRole('button', { name: 'Confirm' }));
  Object.assign(server.state, { status: 'waiting', requestedCompanion: { id: 3, name: 'Lena', online: true } });
  await userEvent.click(await screen.findByRole('button', { name: 'Join session' }));
  expect(await screen.findByRole('heading', { name: 'Asking Lena…' })).toBeInTheDocument();
  expect(server.posts.start.companionId).toBe(3);
});

test('a declined time request is explained', async () => {
  const server = fakeSession();
  joinsLena(server.state);
  mockApi(server.routes);
  await bookAndReachJoin();
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
  await userEvent.click(await screen.findByRole('button', { name: 'Add time' }));
  await userEvent.click(screen.getByRole('button', { name: /\+5 min/ }));
  await screen.findByText(/Waiting for Lena to accept/);

  Object.assign(server.state, { pendingExtension: null, lastExtension: { minutes: 5, accepted: false } });
  expect(await screen.findByText(/Lena can’t stay longer this time/)).toBeInTheDocument();
  expect(screen.getByRole('timer')).toHaveTextContent(/^(30:00|29:59|29:58)$/);
});

test('if the companion you asked for says no, anyone can take it, or you cancel for free', async () => {
  const server = fakeSession({ requestedCompanion: { id: 3, name: 'Lena', online: true }, requestDeclined: true });
  mockApi(server.routes);
  await bookAndReachJoin();
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));

  expect(await screen.findByText('Lena can’t take this one right now.')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Anyone is fine' }));
  expect(await screen.findByRole('heading', { name: 'Finding a companion…' })).toBeInTheDocument();
  expect(server.posts.anyone).toBe(true);

  await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));
  expect(await screen.findByRole('heading', { name: 'Session cancelled' })).toBeInTheDocument();
  expect(screen.getByText(/nothing was charged/)).toBeInTheDocument();
});

test('history lists past sessions and offers to talk to the same companion again', async () => {
  const start = Date.now() - 60 * 60_000;
  mockApi({
    '/api/auth/me': () => jsonResponse(200, alice),
    '/api/sessions': () => jsonResponse(200, [{
      id: 7, status: 'ended', role: 'talker', language: 'Tamil', minutes: 30, bookedMinutes: 30,
      requestedAt: new Date(start).toISOString(), connectedAt: new Date(start).toISOString(),
      endedAt: new Date(start + 12 * 60_000).toISOString(), amountCents: 644, refunded: false,
      companion: { id: 3, name: 'Lena', online: true },
    }]),
  });
  renderAt('/history');
  expect(await screen.findByRole('heading', { name: 'History' })).toBeInTheDocument();
  expect(await screen.findByText(/with Lena/)).toBeInTheDocument();
  expect(screen.getByText('12 of 30 min')).toBeInTheDocument();
  expect(screen.getByText('$6.44')).toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: /Talk to Lena again/ }));
  expect(await screen.findByText('Talking with Lena again')).toBeInTheDocument();
  expect(screen.getByRole('radio', { name: 'Tamil' })).toHaveAttribute('aria-checked', 'true');
});

test('history has a friendly empty state', async () => {
  mockApi({ '/api/auth/me': () => jsonResponse(200, alice), '/api/sessions': () => jsonResponse(200, []) });
  renderAt('/history');
  expect(await screen.findByRole('heading', { name: 'No sessions yet' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Start a session' })).toHaveAttribute('href', '/');
});

describe('companions', () => {
  /**
   * Logs in as Lena, the companion, with a fixed Listen page and no notifications.
   *
   * @param {object} dashboard - What /api/listener/dashboard answers.
   * @param {object} [extra] - More routes, as for {@link mockApi}.
   */
  function listenerApi(dashboard, extra = {}) {
    mockApi({
      '/api/auth/me': () => jsonResponse(200, lena),
      '/api/listener/dashboard': () => jsonResponse(200, dashboard),
      '/api/notifications': () => jsonResponse(200, []),
      ...extra,
    });
  }

  test('home takes companions to the Listen page', async () => {
    listenerApi({ available: false, languages: [], activeSessionId: null, requests: [] });
    renderAt('/');
    expect(await screen.findByRole('heading', { name: 'Listen' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Listen' })).toBeInTheDocument();
  });

  test('going available sends the chosen languages', async () => {
    let sent;
    listenerApi({ available: false, languages: [], activeSessionId: null, requests: [] }, {
      '/api/listener/availability': (options) => {
        sent = JSON.parse(options.body);
        return jsonResponse(200, { available: true, languages: sent.languages });
      },
    });
    renderAt('/listen');
    expect(await screen.findByRole('heading', { name: "You're away" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('checkbox', { name: 'English' }));
    await userEvent.click(screen.getByRole('checkbox', { name: 'Hindi' }));
    expect(sent).toBeUndefined(); // nothing is sent while away

    await userEvent.click(screen.getByRole('switch', { name: /Away/ }));
    expect(sent).toEqual({ available: true, languages: ['English', 'Hindi'] });
  });

  test('a companion accepts a request and answers a request for more time', async () => {
    const now = new Date().toISOString();
    let live = {
      id: 9, status: 'active', role: 'companion', language: 'Telugu', minutes: 30, bookedMinutes: 30,
      displayName: 'Asha', requestedAt: now, connectedAt: now, endedAt: null, freeSeconds: 270,
      pendingExtension: 10, lastExtension: null, serverNow: now, earningsCents: 475, pendingEarningsCents: 158,
    };
    let decision;
    listenerApi(
      {
        available: true, languages: ['Telugu'], activeSessionId: null,
        requests: [{ id: 9, language: 'Telugu', minutes: 30, displayName: 'Asha', requestedAt: now, direct: true, earningsCents: 475 }],
      },
      {
        '/api/listener/requests/9/accept': () => jsonResponse(200, live),
        '/api/sessions/9': () => jsonResponse(200, live),
        '/api/sessions/9/extension': (options) => {
          decision = JSON.parse(options.body);
          live = { ...live, minutes: 40, pendingExtension: null };
          return jsonResponse(200, live);
        },
      },
    );
    renderAt('/listen');
    expect(await screen.findByRole('heading', { name: '1 person is waiting' })).toBeInTheDocument();
    expect(screen.getByText('Asked for you again')).toBeInTheDocument();
    expect(screen.getByText('You earn $4.75')).toBeInTheDocument(); // before accepting

    await userEvent.click(screen.getByRole('button', { name: 'Accept Asha' }));
    expect(await screen.findByRole('heading', { name: "You're listening" })).toBeInTheDocument();
    const ask = screen.getByRole('alertdialog', { name: 'Request for more time' });
    expect(ask).toHaveTextContent('Asha would like 10 more minutes.');
    expect(ask).toHaveTextContent('Saying yes adds $1.58 to what you earn.');

    await userEvent.click(within(ask).getByRole('button', { name: 'Add 10 min' }));
    expect(decision).toEqual({ accept: true });
    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument());
    expect(screen.getByRole('timer')).toHaveTextContent(/^(40:00|39:59|39:58)$/);
  });
});

test('more languages can be searched, in English or in their own script', async () => {
  renderAt('/');
  await userEvent.click(await screen.findByRole('button', { name: /More languages/ }));
  const search = screen.getByRole('searchbox', { name: 'Search languages' });

  await userEvent.type(search, 'বাংলা');
  const list = screen.getByRole('radiogroup', { name: 'All languages' });
  expect(within(list).getAllByRole('radio').map((r) => r.getAttribute('aria-label'))).toEqual(['Bengali']);

  await userEvent.click(within(list).getByRole('radio', { name: 'Bengali' }));
  // The pick joins the quick choices, selected.
  expect(screen.getByRole('radio', { name: 'Bengali' })).toHaveAttribute('aria-checked', 'true');
  await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
  expect(await screen.findByText('Bengali')).toBeInTheDocument();
});

test('skipping ahead in the flow sends you back to the start', async () => {
  renderAt('/speaker-entry');
  expect(await screen.findByRole('heading', { name: 'Say it out loud.' })).toBeInTheDocument();
});

test('old page addresses redirect to the new pages', async () => {
  renderAt('/payment.html');
  expect(await screen.findByRole('heading', { name: 'Confirm your session' })).toBeInTheDocument();
});

test('unknown addresses show a not-found page', async () => {
  renderAt('/no-such-page');
  expect(await screen.findByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
});

describe('crisis numbers follow where you are', () => {
  /**
   * Pretends the browser is set to some languages.
   *
   * @param {string[]} tags - Language tags, such as ['en-US'].
   * @returns {import('vitest').MockInstance} The spy, undone after each test.
   */
  const setLanguages = (tags) => vi.spyOn(navigator, 'languages', 'get').mockReturnValue(tags);
  afterEach(() => vi.restoreAllMocks());

  test('from the browser language region', async () => {
    setLanguages(['en-US']);
    renderAt('/help');
    const crisis = await screen.findByRole('region', { name: 'If you need help right now' });
    expect(crisis).toHaveTextContent('in danger in the United States');
    expect(within(crisis).getByRole('link', { name: '911' })).toHaveAttribute('href', 'tel:911');
    expect(within(crisis).getByRole('link', { name: '988' })).toHaveAttribute('href', 'tel:988');
    expect(within(screen.getByRole('contentinfo')).getByRole('link', { name: '911' })).toBeInTheDocument();
  });

  test('from the time zone, which wins over the language', async () => {
    setLanguages(['en-US']);
    const real = Intl.DateTimeFormat.prototype.resolvedOptions;
    vi.spyOn(Intl.DateTimeFormat.prototype, 'resolvedOptions').mockImplementation(function resolved() {
      return { ...real.call(this), timeZone: 'Asia/Kolkata' };
    });
    renderAt('/help');
    const crisis = await screen.findByRole('region', { name: 'If you need help right now' });
    expect(within(crisis).getByRole('link', { name: '112' })).toHaveAttribute('href', 'tel:112');
    expect(within(crisis).getByRole('link', { name: '14416' })).toHaveAttribute('href', 'tel:14416');
  });

  test('when there is no telling, it stays generic, and you can pick your country', async () => {
    setLanguages(['en']);
    renderAt('/help');
    const footer = screen.getByRole('contentinfo');
    expect(footer).toHaveTextContent('In crisis? Call your local emergency number.');
    const crisis = await screen.findByRole('region', { name: 'If you need help right now' });
    expect(crisis).toHaveTextContent('call your local emergency number now');

    await userEvent.click(within(crisis).getByRole('button', { name: /Find your helpline/ }));
    const panel = screen.getByRole('dialog', { name: 'Helplines by country' });
    await userEvent.type(within(panel).getByRole('searchbox', { name: 'Search countries' }), 'zealand');
    await userEvent.click(within(panel).getByRole('button', { name: /This is my country: New Zealand/ }));

    // Both the footer and the Help card switch, and it's remembered.
    expect(within(footer).getByRole('link', { name: '111' })).toHaveAttribute('href', 'tel:111');
    expect(crisis).toHaveTextContent('in danger in New Zealand');
    expect(localStorage.getItem('unmute_country')).toBe('NZ');
  });
});

test('quick language picks follow the browser and the country', async () => {
  vi.spyOn(navigator, 'languages', 'get').mockReturnValue(['es-MX', 'en']);
  renderAt('/');
  const quick = await screen.findByRole('radiogroup', { name: 'Language' });
  const names = within(quick).getAllByRole('radio').map((r) => r.getAttribute('aria-label'));
  expect(names.slice(0, 2)).toEqual(['Spanish', 'English']);
  expect(within(quick).getByRole('radio', { name: 'Spanish' })).toHaveAttribute('aria-checked', 'true');
  vi.restoreAllMocks();
});

test('helplines for other countries can be searched', async () => {
  renderAt('/help');
  const crisis = await screen.findByRole('region', { name: 'If you need help right now' });
  const toggle = within(crisis).getByRole('button', { name: /Other countries/ });
  await userEvent.click(toggle);

  const panel = screen.getByRole('dialog', { name: 'Helplines by country' });
  await userEvent.type(within(panel).getByRole('searchbox', { name: 'Search countries' }), 'kingdom');
  expect(within(panel).getByText('United Kingdom')).toBeInTheDocument();
  expect(within(panel).queryByText('India')).not.toBeInTheDocument();
  expect(within(panel).getByRole('link', { name: '116 123' })).toHaveAttribute('href', 'tel:116123');

  await userEvent.keyboard('{Escape}');
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  expect(toggle).toHaveFocus();
});

test.each(['/account', '/history'])('%s sends logged-out users to login', async (path) => {
  renderAt(path);
  expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
});

test('the talk/listen switch moves between login pages', async () => {
  renderAt('/login');
  await userEvent.click(await screen.findByRole('link', { name: 'I want to listen' }));
  expect(screen.getByText('Log in to listen.')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'I want to listen' })).toHaveAttribute('aria-current', 'page');
});

test('logging in sends the CSRF token and shows you in the top bar', async () => {
  mockApi({ '/api/auth/login': () => jsonResponse(200, alice) });
  renderAt('/login');

  await userEvent.type(await screen.findByLabelText('Username'), 'alice');
  await userEvent.type(screen.getByLabelText('Password'), 'correct-horse');
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

  expect(await screen.findByRole('link', { name: 'Account: Alice Rao' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'History' })).toBeInTheDocument();
  const [, options] = fetch.mock.calls.find(([url]) => url === '/api/auth/login');
  expect(options.headers['X-XSRF-TOKEN']).toBe('test-token');
  expect(JSON.parse(options.body)).toEqual({ username: 'alice', password: 'correct-horse' });
});

test('shows the server error when login fails', async () => {
  mockApi({ '/api/auth/login': () => jsonResponse(401, { message: 'Invalid username or password' }) });
  renderAt('/login');

  await userEvent.type(await screen.findByLabelText('Username'), 'alice');
  await userEvent.type(screen.getByLabelText('Password'), 'nope');
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('Invalid username or password');
});

test('account page shows the profile and logs out', async () => {
  mockApi({
    '/api/auth/me': () => jsonResponse(200, alice),
    '/api/auth/logout': () => Promise.resolve({ status: 204, ok: true }),
  });
  renderAt('/account');
  expect(await screen.findByRole('heading', { name: 'Alice Rao' })).toBeInTheDocument();
  expect(screen.getByLabelText('Name')).toHaveValue('Alice Rao');

  await userEvent.click(screen.getByRole('button', { name: 'Log out' }));
  expect(await screen.findByRole('link', { name: 'Log in' })).toBeInTheDocument();
});

test('the account page changes the password', async () => {
  mockApi({
    '/api/auth/me': () => jsonResponse(200, alice),
    '/api/auth/password': (options) =>
      JSON.parse(options.body).currentPassword === 'correct-horse'
        ? Promise.resolve({ status: 204, ok: true })
        : jsonResponse(400, { message: 'Current password is incorrect' }),
  });
  renderAt('/account');
  const form = await screen.findByRole('form', { name: 'Password' });
  /**
   * Fills in the password form and submits it.
   *
   * @param {string} current - The current password.
   * @param {string} next - The new password.
   * @param {string} repeat - The new password again.
   * @returns {Promise<void>} Resolves once submitted.
   */
  const fill = async (current, next, repeat) => {
    for (const [label, value] of [['Current password', current], ['New password', next], ['Confirm new password', repeat]]) {
      const input = within(form).getByLabelText(label);
      await userEvent.clear(input);
      await userEvent.type(input, value);
    }
    await userEvent.click(within(form).getByRole('button', { name: 'Update password' }));
  };

  await fill('correct-horse', 'battery-staple', 'battery-stapler');
  expect(within(form).getByRole('alert')).toHaveTextContent("don't match");
  expect(fetch.mock.calls.some(([url]) => url === '/api/auth/password')).toBe(false);

  await fill('wrong', 'battery-staple', 'battery-staple');
  expect(await within(form).findByRole('alert')).toHaveTextContent('Current password is incorrect');

  await fill('correct-horse', 'battery-staple', 'battery-staple');
  expect(await within(form).findByText('Password updated.')).toBeInTheDocument();
  expect(within(form).getByLabelText('Current password')).toHaveValue('');
});

describe('companion earnings and alerts', () => {
  const finances = (overrides = {}) => ({
    balanceCents: 475, totalEarnedCents: 475, paidOutCents: 0, companionPercent: 80, bank: null,
    earnings: [{ sessionId: 1, displayName: 'Asha', language: 'Telugu', minutesListened: 30,
      endedAt: new Date().toISOString(), earningsCents: 475, coveredByUnmute: false }],
    payouts: [], ...overrides,
  });

  test('a companion adds a bank account and transfers their balance', async () => {
    let state = finances();
    let bankBody;
    let payoutBody;
    mockApi({
      '/api/auth/me': () => jsonResponse(200, lena),
      '/api/notifications': () => jsonResponse(200, []),
      '/api/listener/finances': () => jsonResponse(200, state),
      '/api/listener/bank-account': (options) => {
        bankBody = JSON.parse(options.body);
        state = { ...state, bank: { holderName: 'Lena Das', bankName: 'Test Bank', last4: '3456' } };
        return jsonResponse(200, state.bank);
      },
      '/api/listener/payouts': (options) => {
        payoutBody = JSON.parse(options.body);
        state = { ...state, balanceCents: 0, paidOutCents: 475 };
        return jsonResponse(201, { id: 1, amountCents: 475, bankName: 'Test Bank', last4: '3456', createdAt: new Date().toISOString() });
      },
    });
    renderAt('/earnings');
    expect(await screen.findByRole('heading', { name: 'Earnings' })).toBeInTheDocument();
    const balance = screen.getByRole('region', { name: 'Balance' });
    expect(balance).toHaveTextContent('$4.75');
    expect(balance).toHaveTextContent('Add a bank account to transfer');
    expect(screen.getByText('Listened to Asha')).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Account holder'), 'Lena Das');
    await userEvent.type(screen.getByLabelText('Bank'), 'Test Bank');
    await userEvent.type(screen.getByLabelText('Account number or IBAN'), '000011113456');
    await userEvent.click(screen.getByRole('button', { name: 'Save bank account' }));
    expect(bankBody).toEqual({ holderName: 'Lena Das', bankName: 'Test Bank', accountNumber: '000011113456' });

    expect(await screen.findByText('Test Bank ••••3456')).toBeInTheDocument();
    expect(screen.getByLabelText('Amount')).toHaveValue('4.75');
    await userEvent.click(screen.getByRole('button', { name: 'Transfer to Test Bank ••••3456' }));
    expect(payoutBody).toEqual({ amountCents: 475 });
    expect(await screen.findByText('$4.75 is on its way to Test Bank ••••3456.')).toBeInTheDocument();
  });

  test('the bell shows who asked for you while you were away', async () => {
    let readCalled = false;
    mockApi({
      '/api/auth/me': () => jsonResponse(200, lena),
      '/api/listener/dashboard': () => jsonResponse(200, { available: false, languages: [], activeSessionId: null, requests: [] }),
      '/api/notifications': () => jsonResponse(200, [{
        id: 4, kind: 'asked_for_you', sessionId: 9, talkerName: 'Asha', language: 'Telugu', minutes: 30,
        earningsCents: 475, createdAt: new Date().toISOString(), read: false, stillWaiting: true,
      }]),
      '/api/notifications/read': () => {
        readCalled = true;
        return Promise.resolve({ status: 204, ok: true });
      },
    });
    renderAt('/listen');
    const bell = await screen.findByRole('button', { name: 'Notifications, 1 new' });
    await userEvent.click(bell);
    const panel = screen.getByRole('dialog', { name: 'Notifications' });
    expect(panel).toHaveTextContent('Asha asked for you');
    expect(panel).toHaveTextContent("you'd earn $4.75");
    expect(readCalled).toBe(true);
    expect(screen.getByRole('button', { name: 'Notifications' })).toBeInTheDocument();
    expect(within(panel).getByRole('button', { name: /They're waiting/ })).toBeInTheDocument();
  });

  test('requests made for you show up even while you are away', async () => {
    const now = new Date().toISOString();
    mockApi({
      '/api/auth/me': () => jsonResponse(200, lena),
      '/api/notifications': () => jsonResponse(200, []),
      '/api/listener/dashboard': () => jsonResponse(200, {
        available: false, languages: ['Telugu'], activeSessionId: null,
        requests: [{ id: 9, language: 'Telugu', minutes: 30, displayName: 'Asha', requestedAt: now, direct: true, earningsCents: 475 }],
      }),
    });
    renderAt('/listen');
    expect(await screen.findByRole('heading', { name: 'Someone is asking for you' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Accept Asha' })).toBeInTheDocument();
  });

  test('a talker waiting for an away companion is told they were notified', async () => {
    const server = fakeSession({ requestedCompanion: { id: 3, name: 'Lena', online: false } });
    mockApi(server.routes);
    await bookAndReachJoin();
    await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
    expect(await screen.findByText(/Lena is away right now. We’ve sent them a notification/)).toBeInTheDocument();
  });
});

test('when the companion ends early, the talker only pays for the minutes talked', async () => {
  const server = fakeSession();
  joinsLena(server.state);
  mockApi(server.routes);
  await bookAndReachJoin();
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
  await screen.findByRole('heading', { name: "You're in session" });

  // Lena ends it at 12 minutes: 12 minutes at 99c per 5, plus the 50c fee.
  const connected = Date.parse(server.state.connectedAt);
  Object.assign(server.state, {
    status: 'ended', endedBy: 'companion', refunded: false, amountCents: 287,
    connectedAt: new Date(connected - 12 * 60_000).toISOString(), endedAt: new Date(connected).toISOString(),
  });
  expect(await screen.findByText(/Lena ended early, so you only pay for the minutes you talked/)).toBeInTheDocument();
  expect(screen.getByText('$2.87')).toBeInTheDocument();
  expect(screen.getByText('Lena ended the session.')).toBeInTheDocument();
});

describe('accounts, safety and calls', () => {
  test('signing up needs agreeing to the terms, which is sent along', async () => {
    let body;
    mockApi({ '/api/auth/signup': (options) => { body = JSON.parse(options.body); return jsonResponse(201, alice); } });
    renderAt('/signup');
    await userEvent.type(await screen.findByLabelText('Full name'), 'Alice Rao');
    await userEvent.type(screen.getByLabelText('Email'), 'alice@example.test');
    await userEvent.type(screen.getByLabelText('Username'), 'alice');
    await userEvent.type(screen.getByLabelText('Password'), 'correct-horse');
    const terms = screen.getByRole('checkbox', { name: /agree to the Terms/ });
    expect(terms).toBeRequired();
    await userEvent.click(terms);
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));
    await waitFor(() => expect(body).toMatchObject({ username: 'alice', acceptTerms: true }));
  });

  test('a forgotten password can be reset by email', async () => {
    let asked;
    mockApi({
      '/api/auth/forgot-password': (options) => {
        asked = JSON.parse(options.body);
        return Promise.resolve({ status: 204, ok: true });
      },
    });
    renderAt('/login');
    await userEvent.click(await screen.findByRole('link', { name: 'Forgot password?' }));
    await userEvent.type(await screen.findByLabelText('Email'), 'asha@example.test');
    await userEvent.click(screen.getByRole('button', { name: 'Send reset link' }));
    expect(await screen.findByRole('heading', { name: 'Check your email' })).toBeInTheDocument();
    expect(asked).toEqual({ email: 'asha@example.test' });
  });

  test('a reset link sets a new password and goes to login', async () => {
    let body;
    mockApi({
      '/api/auth/reset-password': (options) => {
        body = JSON.parse(options.body);
        return Promise.resolve({ status: 204, ok: true });
      },
    });
    renderAt('/reset-password?token=abc123');
    await userEvent.type(await screen.findByLabelText('New password'), 'battery-staple');
    await userEvent.type(screen.getByLabelText('Confirm new password'), 'battery-stapler');
    await userEvent.click(screen.getByRole('button', { name: 'Save new password' }));
    expect(await screen.findByRole('alert')).toHaveTextContent("The passwords don't match.");

    await userEvent.clear(screen.getByLabelText('Confirm new password'));
    await userEvent.type(screen.getByLabelText('Confirm new password'), 'battery-staple');
    await userEvent.click(screen.getByRole('button', { name: 'Save new password' }));
    expect(await screen.findByText('Password changed. You can log in now.')).toBeInTheDocument();
    expect(body).toEqual({ token: 'abc123', newPassword: 'battery-staple' });
  });

  test('the terms and privacy pages are linked from every page', async () => {
    renderAt('/');
    const legal = await screen.findByRole('navigation', { name: 'Legal' });
    await userEvent.click(within(legal).getByRole('link', { name: 'Terms' }));
    expect(await screen.findByRole('heading', { name: 'Terms of service' })).toBeInTheDocument();
    expect(screen.getByText(/not a crisis or emergency service/)).toBeInTheDocument();
    await userEvent.click(within(legal).getByRole('link', { name: 'Privacy' }));
    expect(await screen.findByRole('heading', { name: 'Privacy policy' })).toBeInTheDocument();
    expect(screen.getByText(/never record or store the audio of a call/)).toBeInTheDocument();
  });

  test('after a session, the talker can say how it felt and report the companion', async () => {
    const server = fakeSession();
    joinsLena(server.state);
    let feedback;
    let report;
    server.routes['/api/sessions/7/feedback'] = (options) => {
      feedback = JSON.parse(options.body);
      return Promise.resolve({ status: 204, ok: true });
    };
    server.routes['/api/sessions/7/report'] = (options) => {
      report = JSON.parse(options.body);
      return jsonResponse(201);
    };
    mockApi(server.routes);
    await bookAndReachJoin();
    await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
    // No WebRTC in the test browser: the call panel says so rather than failing.
    expect(await screen.findByText(/Voice calls don't work in this browser/)).toBeInTheDocument();
    await userEvent.click(await screen.findByRole('button', { name: 'End session' }));
    await userEvent.click(screen.getByRole('button', { name: 'End now' }));

    await screen.findByRole('heading', { name: 'Thank you for talking' });
    await userEvent.click(screen.getByRole('radio', { name: /Good/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Send' }));
    expect(await screen.findByText(/Thank you for telling us/)).toBeInTheDocument();
    expect(feedback).toEqual({ rating: 4, comment: '' });

    await userEvent.click(screen.getByRole('button', { name: 'Report' }));
    const dialog = screen.getByRole('dialog', { name: 'Report Lena' });
    await userEvent.click(within(dialog).getByRole('button', { name: 'Send report' }));
    expect(within(dialog).getByRole('alert')).toHaveTextContent('Choose what happened.');
    await userEvent.click(within(dialog).getByRole('radio', { name: /Rude, threatening/ }));
    await userEvent.type(within(dialog).getByLabelText(/Tell us more/), 'Was unkind');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Send report' }));
    expect(await screen.findByRole('dialog', { name: 'Thank you for telling us' })).toBeInTheDocument();
    expect(report).toEqual({ reason: 'HARASSMENT', details: 'Was unkind', alsoBlock: true });

    await userEvent.keyboard('{Escape}');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByText("You won't be matched with Lena again.")).toBeInTheDocument();
  });

  test('new companions take the pledge, then wait for review', async () => {
    let me = { ...lena, companionStatus: 'pending', pledged: false };
    mockApi({
      '/api/auth/me': () => jsonResponse(200, me),
      '/api/notifications': () => jsonResponse(200, []),
      '/api/listener/pledge': () => {
        me = { ...me, pledged: true };
        return Promise.resolve({ status: 204, ok: true });
      },
    });
    renderAt('/listen');
    const button = await screen.findByRole('button', { name: 'Take the pledge' });
    expect(button).toBeDisabled();
    await userEvent.click(screen.getByRole('checkbox', { name: 'I agree to the companion pledge' }));
    await userEvent.click(button);
    expect(await screen.findByRole('heading', { name: "We're reviewing your application" })).toBeInTheDocument();
  });

  test('admins review reports', async () => {
    const root = { ...alice, username: 'root', admin: true };
    let decision;
    mockApi({
      '/api/auth/me': () => jsonResponse(200, root),
      '/api/admin/reports?status=open': () => jsonResponse(200, [{
        id: 5, reason: 'harassment', details: 'Was rude', createdAt: new Date().toISOString(), status: 'open',
        reporterRole: 'talker', sessionId: 7, sessionLanguage: 'Telugu', minutesTogether: 12, reviewNote: null,
        reported: { id: 3, username: 'lena', name: 'Lena Das', role: 'listener', guest: false, suspended: false, reportCount: 1 },
      }]),
      '/api/admin/reports/5/review': (options) => {
        decision = JSON.parse(options.body);
        return jsonResponse(200, { id: 5 });
      },
    });
    renderAt('/admin');
    expect(await screen.findByText('Rude, threatening or bullying')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Review' })).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Note (optional)'), 'Confirmed');
    await userEvent.click(screen.getByRole('button', { name: 'Suspend lena' }));
    expect(await screen.findByRole('heading', { name: 'Nothing here' })).toBeInTheDocument();
    expect(decision).toEqual({ action: 'suspend', note: 'Confirmed' });
  });

  test('guests see what being a guest means on their account page', async () => {
    const guest = { id: 9, name: 'Guest', email: null, username: 'guest-1a2b3c4d', role: 'speaker', guest: true };
    mockApi({ '/api/auth/me': () => jsonResponse(200, guest), '/api/blocks': () => jsonResponse(200, []) });
    renderAt('/account');
    expect(await screen.findByRole('heading', { name: "You're using Unmute as a guest" })).toBeInTheDocument();
    expect(screen.queryByLabelText('Email')).not.toBeInTheDocument();
    expect(await screen.findByText("You haven't blocked anyone.")).toBeInTheDocument();
  });
});

describe('accessibility (axe)', () => {
  /**
   * Runs axe on the whole page and lists what it finds, so a failure names the problem.
   *
   * @returns {Promise<string[]>} One line per problem: rule id, then the elements involved.
   */
  async function problems() {
    // jsdom draws nothing, so axe can't measure colour contrast here; that's checked against the palette instead.
    const result = await axe.run(document.body, { rules: { 'color-contrast': { enabled: false } } });
    return result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`);
  }

  const pages = [
    ['home', '/', {}, 'Say it out loud.'],
    ['log in', '/login', {}, 'Welcome back'],
    ['sign up', '/signup', {}, 'Create your account'],
    ['help', '/help', {}, 'Help'],
    ['terms', '/terms', {}, 'Terms of service'],
    ['forgot password', '/forgot-password', {}, 'Forgot your password?'],
    ['account', '/account', { '/api/auth/me': () => jsonResponse(200, alice), '/api/blocks': () => jsonResponse(200, []) }, 'Alice Rao'],
    ['history', '/history', { '/api/auth/me': () => jsonResponse(200, alice), '/api/sessions': () => jsonResponse(200, []) }, 'No sessions yet'],
    ['listen', '/listen', {
      '/api/auth/me': () => jsonResponse(200, lena),
      '/api/notifications': () => jsonResponse(200, []),
      '/api/listener/dashboard': () => jsonResponse(200, { available: true, languages: ['English'], activeSessionId: null, requests: [] }),
    }, 'No one is waiting'],
  ];

  test.each(pages)('the %s page has no problems axe can find', async (_name, path, routes, heading) => {
    mockApi(routes);
    renderAt(path);
    await screen.findByRole('heading', { name: heading });
    expect(await problems()).toEqual([]);
  });

  test('the report dialog has no problems axe can find', async () => {
    const start = Date.now() - 60 * 60_000;
    mockApi({
      '/api/auth/me': () => jsonResponse(200, alice),
      '/api/sessions': () => jsonResponse(200, [{
        id: 7, status: 'ended', role: 'talker', language: 'Tamil', minutes: 30, bookedMinutes: 30,
        requestedAt: new Date(start).toISOString(), connectedAt: new Date(start).toISOString(),
        endedAt: new Date(start + 12 * 60_000).toISOString(), amountCents: 644, refunded: false,
        companion: { id: 3, name: 'Lena', online: false },
      }]),
    });
    renderAt('/history');
    await screen.findByText(/with Lena/);
    await userEvent.click(screen.getByRole('button', { name: /Report Lena/ }));
    expect(screen.getByRole('dialog', { name: 'Report Lena' })).toBeInTheDocument();
    expect(await problems()).toEqual([]);
  });

  test('the first Tab reaches a skip link to the page content', async () => {
    renderAt('/');
    await screen.findByRole('heading', { name: 'Say it out loud.' });
    await userEvent.tab();
    expect(screen.getByRole('link', { name: 'Skip to content' })).toHaveFocus();
    expect(screen.getByRole('link', { name: 'Skip to content' })).toHaveAttribute('href', '#main');
  });
});
