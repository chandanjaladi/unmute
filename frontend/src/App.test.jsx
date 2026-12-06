import { act, fireEvent, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';

function jsonResponse(status, body) {
  return Promise.resolve({
    status,
    ok: status >= 200 && status < 300,
    json: () => (body === undefined ? Promise.reject(new Error('no body')) : Promise.resolve(body)),
  });
}

const alice = { id: 1, name: 'Alice Rao', email: 'alice@example.test', username: 'alice', role: 'speaker' };

// Logged out unless a test says otherwise.
function mockApi(routes = {}) {
  fetch.mockImplementation((url, options = {}) => routes[url]?.(options) ?? jsonResponse(401));
}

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

test('a speaker goes from choose to confirm to join to the session', async () => {
  renderAt('/');
  await userEvent.click(await screen.findByRole('radio', { name: 'Hindi' }));
  fireEvent.change(screen.getByLabelText(/How long/), { target: { value: '10' } });
  await userEvent.click(screen.getByRole('button', { name: 'Continue' }));

  // Confirm shows what was picked.
  expect(await screen.findByRole('heading', { name: 'Confirm your session' })).toBeInTheDocument();
  expect(screen.getByText('Hindi')).toBeInTheDocument();
  expect(screen.getByText('10 min')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Confirm' }));

  expect(await screen.findByRole('heading', { name: 'What should we call you?' })).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));

  expect(await screen.findByRole('timer')).toHaveTextContent(/^(10:00|9:59)$/);
  expect(screen.getByText(/Anonymous · Hindi/)).toBeInTheDocument();

  // Ending asks first, and inside the first 5 minutes it's free.
  await userEvent.click(screen.getByRole('button', { name: 'End session' }));
  await userEvent.click(screen.getByRole('button', { name: 'Keep talking' }));
  await userEvent.click(screen.getByRole('button', { name: 'End session' }));
  await userEvent.click(screen.getByRole('button', { name: 'End now' }));

  expect(await screen.findByRole('heading', { name: 'Thank you for talking' })).toBeInTheDocument();
  expect(screen.getByText(/so this one is free/)).toBeInTheDocument();
  expect(fetch.mock.calls.some(([url]) => url.startsWith('/api/sessions'))).toBe(false);
  await userEvent.click(screen.getByRole('button', { name: 'Back home' }));
  expect(await screen.findByRole('heading', { name: 'Say it out loud.' })).toBeInTheDocument();
});

async function bookAndReachJoin(language = 'Hindi') {
  renderAt('/');
  await userEvent.click(await screen.findByRole('radio', { name: language }));
  await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
  await userEvent.click(await screen.findByRole('button', { name: 'Confirm' }));
  await screen.findByRole('heading', { name: 'What should we call you?' });
}

test('the name you share may only contain letters', async () => {
  await bookAndReachJoin();
  const input = screen.getByLabelText('Your name');

  await userEvent.type(input, 'R2D2');
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
  expect(input).toHaveAttribute('aria-invalid', 'true');
  expect(screen.getByText(/Use letters only/)).toBeInTheDocument();
  expect(screen.queryByRole('timer')).not.toBeInTheDocument();

  await userEvent.clear(input);
  await userEvent.type(input, '  Asha   Rao ');
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
  expect(await screen.findByText(/As Asha Rao · Hindi/)).toBeInTheDocument();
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

test('a logged-in session is recorded, can be extended, and shows up in history', async () => {
  const record = {
    id: 7, language: 'Hindi', minutes: 30, displayName: null, startedAt: new Date().toISOString(),
    endedAt: null, amountCents: 644, refunded: false, active: true,
  };
  const calls = [];
  mockApi({
    '/api/auth/me': () => jsonResponse(200, alice),
    '/api/sessions': (options) => {
      calls.push(options.method);
      return options.method === 'POST'
        ? jsonResponse(201, record)
        : jsonResponse(200, [{ ...record, endedAt: new Date(Date.now() + 12 * 60_000).toISOString() }]);
    },
    '/api/sessions/7/extend': (options) => {
      expect(JSON.parse(options.body)).toEqual({ minutes: 10 });
      return jsonResponse(200, { ...record, minutes: 40, amountCents: 842 });
    },
    '/api/sessions/7/end': () =>
      jsonResponse(200, { ...record, minutes: 40, amountCents: 842, endedAt: new Date().toISOString(), refunded: true }),
  });

  await bookAndReachJoin();
  await userEvent.click(screen.getByRole('button', { name: 'Join session' }));
  expect(await screen.findByRole('timer')).toHaveTextContent(/^(30:00|29:59)$/);

  await userEvent.click(screen.getByRole('button', { name: 'Add time' }));
  await userEvent.click(screen.getByRole('button', { name: /\+10 min/ }));
  expect(await screen.findByRole('timer')).toHaveTextContent(/^(40:00|39:59)$/);

  await userEvent.click(screen.getByRole('button', { name: 'End session' }));
  await userEvent.click(screen.getByRole('button', { name: 'End now' }));
  await userEvent.click(await screen.findByRole('button', { name: 'See history' }));

  expect(await screen.findByRole('heading', { name: 'History' })).toBeInTheDocument();
  expect(screen.getByText('1 session')).toBeInTheDocument();
  expect(screen.getByText(/12 of 30 min · anonymous/)).toBeInTheDocument();
  expect(screen.getByText('$6.44')).toBeInTheDocument();
  expect(calls).toEqual(['POST', 'GET']);
});

test('history has a friendly empty state', async () => {
  mockApi({ '/api/auth/me': () => jsonResponse(200, alice), '/api/sessions': () => jsonResponse(200, []) });
  renderAt('/history');
  expect(await screen.findByRole('heading', { name: 'No sessions yet' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Start a session' })).toHaveAttribute('href', '/');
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

test('help leads with urgent-help numbers', async () => {
  renderAt('/help');
  const crisis = await screen.findByRole('region', { name: 'If you need help right now' });
  expect(within(crisis).getByRole('link', { name: '14416' })).toHaveAttribute('href', 'tel:14416');
  expect(within(crisis).getByRole('link', { name: '112' })).toHaveAttribute('href', 'tel:112');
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
