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
  fetch.mockImplementation((url) => routes[url]?.() ?? jsonResponse(401));
}

function renderAt(path, props = { showIntro: false }) {
  window.history.pushState({}, '', path);
  return render(<App {...props} />);
}

beforeEach(() => {
  sessionStorage.clear();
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

  await userEvent.click(screen.getByRole('button', { name: 'End session' }));
  expect(await screen.findByRole('heading', { name: 'Say it out loud.' })).toBeInTheDocument();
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

test.each(['/account', '/history'])('%s sends logged-out users to login', async (path) => {
  renderAt(path);
  expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
});

test('the Speaker/Listener switch moves between login pages', async () => {
  renderAt('/login');
  await userEvent.click(await screen.findByRole('link', { name: 'Listener' }));
  expect(screen.getByText('Log in to listen.')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Listener' })).toHaveAttribute('aria-current', 'page');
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
