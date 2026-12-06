import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';

function jsonResponse(status, body) {
  return Promise.resolve({
    status,
    ok: status >= 200 && status < 300,
    json: () => (body === undefined ? Promise.reject(new Error('no body')) : Promise.resolve(body)),
  });
}

const alice = { id: 1, name: 'Alice', email: 'alice@example.test', username: 'alice', role: 'speaker' };

// Logged out unless a test says otherwise.
function mockApi(routes = {}) {
  fetch.mockImplementation((url) => routes[url]?.() ?? jsonResponse(401));
}

function renderAt(path) {
  window.history.pushState({}, '', path);
  return render(<App />);
}

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  localStorage.setItem('hasSeenIntro', 'true'); // skip the 4-second intro animation
  document.cookie = 'XSRF-TOKEN=test-token';
  global.fetch = jest.fn();
  mockApi();
});

test('home shows Create Session and a logged-out menu', async () => {
  renderAt('/');
  expect(await screen.findByRole('heading', { name: 'Create Session' })).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Menu' }));
  expect(screen.getByRole('button', { name: 'Log in' })).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Help' })).toBeInTheDocument();
});

test('a speaker goes from home through payment and entry to the session timer', async () => {
  renderAt('/');
  await userEvent.selectOptions(await screen.findByLabelText('language'), 'Hindi');
  await userEvent.selectOptions(screen.getByLabelText('duration'), '10');
  await userEvent.click(screen.getByRole('button', { name: 'Unmute' }));

  // Payment shows what was picked, not hardcoded values.
  expect(await screen.findByRole('heading', { name: 'payment' })).toBeInTheDocument();
  expect(screen.getByText('Hindi')).toBeInTheDocument();
  expect(screen.getByText('10 mins')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'proceed to checkout' }));

  expect(await screen.findByRole('heading', { name: 'Enter Session' })).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Join Session' }));

  expect(await screen.findByRole('timer')).toHaveTextContent(/^(10:00|9:59)$/);
  expect(screen.getByText(/Joined anonymously/)).toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: 'End session' }));
  expect(await screen.findByRole('heading', { name: 'Create Session' })).toBeInTheDocument();
});

test('skipping ahead in the flow sends you back to the start', async () => {
  renderAt('/speaker-entry');
  expect(await screen.findByRole('heading', { name: 'Create Session' })).toBeInTheDocument();
});

test('old page addresses redirect to the new pages', async () => {
  renderAt('/payment.html');
  expect(await screen.findByRole('heading', { name: 'payment' })).toBeInTheDocument();
});

test('unknown addresses show a not-found page', async () => {
  renderAt('/no-such-page');
  expect(await screen.findByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
});

test('help page loads', async () => {
  renderAt('/help');
  expect(await screen.findByRole('heading', { name: 'If you need help right now' })).toBeInTheDocument();
});

test.each(['/account', '/history'])('%s sends logged-out users to login', async (path) => {
  renderAt(path);
  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument();
});

test('logging in sends the CSRF token and updates the menu', async () => {
  mockApi({ '/api/auth/login': () => jsonResponse(200, alice) });
  renderAt('/login');

  await userEvent.type(await screen.findByLabelText('Username'), 'alice');
  await userEvent.type(screen.getByLabelText('Password'), 'correct-horse');
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

  expect(await screen.findByText('Signed in as alice')).toBeInTheDocument();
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

test('a logged-in speaker can open account settings and history', async () => {
  mockApi({ '/api/auth/me': () => jsonResponse(200, alice) });
  renderAt('/account');
  expect(await screen.findByRole('heading', { name: 'Account settings' })).toBeInTheDocument();
  expect(screen.getByLabelText('Name')).toHaveValue('Alice');
});
