import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

const EMPTY = { name: '', email: '', username: '', password: '', confirmPassword: '' };

// role="listener" creates a listener account; otherwise a speaker account.
function Signup({ role }) {
  const asListener = role === 'listener';
  const { signup } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const update = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match');
      return;
    }
    setSubmitting(true);
    try {
      const { name, email, username, password } = form;
      await signup({ name: name.trim(), email: email.trim(), username: username.trim(), password },
                   { asListener });
      navigate(asListener ? '/listener-login' : '/login', {
        state: { notice: 'Account created. You can log in now.' },
      });
    } catch (err) {
      setError(err.message);
      setSubmitting(false);
    }
  };

  return (
    <div className="card">
      <h2>{asListener ? 'Become a listener' : 'Sign up'}</h2>
      {error && <p className="error" role="alert">{error}</p>}
      <form onSubmit={handleSubmit}>
        <label>
          Full name
          <input type="text" autoComplete="name" value={form.name} onChange={update('name')}
                 maxLength={100} required />
        </label>
        <label>
          Email
          <input type="email" autoComplete="email" value={form.email} onChange={update('email')} required />
        </label>
        <label>
          Username
          <input type="text" autoComplete="username" value={form.username} onChange={update('username')}
                 minLength={3} maxLength={30} pattern="[A-Za-z0-9_.]+"
                 title="Letters, numbers, _ and ." required />
        </label>
        <label>
          Password
          <input type="password" autoComplete="new-password" value={form.password}
                 onChange={update('password')} minLength={8} maxLength={72} required />
        </label>
        <label>
          Confirm password
          <input type="password" autoComplete="new-password" value={form.confirmPassword}
                 onChange={update('confirmPassword')} required />
        </label>
        <button type="submit" disabled={submitting}>
          {submitting ? 'Creating account…' : 'Sign up'}
        </button>
      </form>
      <p className="muted">
        Already have an account?{' '}
        <Link to={asListener ? '/listener-login' : '/login'}>Log in</Link>
      </p>
    </div>
  );
}

export default Signup;
