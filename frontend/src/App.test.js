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

beforeEach(() => {
  window.history.pushState({}, '', '/');
  document.cookie = 'XSRF-TOKEN=test-token';
  global.fetch = jest.fn();
});

test('shows login and signup when nobody is logged in', async () => {
  fetch.mockImplementation(() => jsonResponse(401));
  render(<App />);
  expect(await screen.findByRole('link', { name: 'Log in' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Sign up' })).toBeInTheDocument();
  expect(fetch).toHaveBeenCalledWith('/api/auth/me', expect.objectContaining({ method: 'GET' }));
});

test('logging in sends the CSRF token and shows the user', async () => {
  fetch.mockImplementation((url) => (url === '/api/auth/login' ? jsonResponse(200, alice) : jsonResponse(401)));
  window.history.pushState({}, '', '/login');
  render(<App />);

  await userEvent.type(await screen.findByLabelText('Username'), 'alice');
  await userEvent.type(screen.getByLabelText('Password'), 'correct-horse');
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

  expect(await screen.findByText('alice')).toBeInTheDocument();
  const [, options] = fetch.mock.calls.find(([url]) => url === '/api/auth/login');
  expect(options.headers['X-XSRF-TOKEN']).toBe('test-token');
  expect(JSON.parse(options.body)).toEqual({ username: 'alice', password: 'correct-horse' });
});

test('shows the server error when login fails', async () => {
  fetch.mockImplementation((url) =>
    url === '/api/auth/login' ? jsonResponse(401, { message: 'Invalid username or password' }) : jsonResponse(401));
  window.history.pushState({}, '', '/login');
  render(<App />);

  await userEvent.type(await screen.findByLabelText('Username'), 'alice');
  await userEvent.type(screen.getByLabelText('Password'), 'nope');
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('Invalid username or password');
});

test('listener account page sends logged-out users to listener login', async () => {
  fetch.mockImplementation(() => jsonResponse(401));
  window.history.pushState({}, '', '/account');
  render(<App />);
  expect(await screen.findByRole('heading', { name: 'Listener login' })).toBeInTheDocument();
});
