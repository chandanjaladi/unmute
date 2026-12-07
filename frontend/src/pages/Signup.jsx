import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';
import AuthPoints from '../components/AuthPoints';
import RoleSwitch from '../components/RoleSwitch';
import SplitPage from '../components/SplitPage';

const EMPTY = { name: '', email: '', username: '', password: '', acceptTerms: false };

/**
 * The sign-up page, for either kind of account. Afterwards it goes to the matching login page,
 * carrying along where the person was going.
 *
 * @param {object} props
 * @param {'listener'} [props.role] - 'listener' creates a companion account; leave out for talking.
 * @returns {import('react').ReactElement} The sign-up page.
 */
function Signup({ role }) {
  const asListener = role === 'listener';
  const { signup } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  /**
   * Makes a change handler for one form field.
   *
   * @param {'name' | 'email' | 'username' | 'password'} field - The field.
   * @returns {(e: import('react').ChangeEvent<HTMLInputElement>) => void} Saves that field's new value.
   */
  const update = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  /**
   * Creates the account and goes to login, or shows why it failed.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once done.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const { name, email, username, password } = form;
      await signup(
        { name: name.trim(), email: email.trim(), username: username.trim(), password, acceptTerms: form.acceptTerms },
        { asListener },
      );
      navigate(asListener ? '/listener-login' : '/login', {
        state: { notice: 'Account created. You can log in now.', from: location.state?.from },
      });
    } catch (err) {
      setError(err.message);
      setSubmitting(false);
    }
  };

  return (
    <SplitPage
      aside={
        <>
          <header className="page-head page-head--start">
            <h1>{asListener ? 'Become a companion' : 'Create your account'}</h1>
            <p>{asListener ? 'Be a calm voice for someone who needs to be heard.' : 'Optional. You can talk without one.'}</p>
          </header>
          <AuthPoints asListener={asListener} />
        </>
      }
    >
      <div className="card">
        <RoleSwitch mode="signup" asListener={asListener} />
        <form className="stack" onSubmit={handleSubmit}>
          {error && <Alert tone="error">{error}</Alert>}
          <div className="field">
            <label className="field__label" htmlFor="name">Full name</label>
            <input id="name" className="input" type="text" autoComplete="name" value={form.name}
                   onChange={update('name')} maxLength={100} required />
          </div>
          <div className="field">
            <label className="field__label" htmlFor="email">Email</label>
            <input id="email" className="input" type="email" autoComplete="email" value={form.email}
                   onChange={update('email')} required />
          </div>
          <div className="field">
            <label className="field__label" htmlFor="username">Username</label>
            <input id="username" className="input" type="text" autoComplete="username" value={form.username}
                   onChange={update('username')} minLength={3} maxLength={30} pattern="[A-Za-z0-9_.]+"
                   title="Letters, numbers, _ and ." required />
          </div>
          <div className="field">
            <label className="field__label" htmlFor="password">Password</label>
            <input id="password" className="input" type="password" autoComplete="new-password" value={form.password}
                   onChange={update('password')} minLength={8} maxLength={72} aria-describedby="password-hint"
                   required />
            <span className="field__hint" id="password-hint">At least 8 characters.</span>
          </div>
          <label className="check">
            <input type="checkbox" checked={form.acceptTerms} required
                   onChange={(e) => setForm({ ...form, acceptTerms: e.target.checked })} />
            <span>
              I'm 18 or older and agree to the <Link to="/terms" target="_blank">Terms</Link> and
              the <Link to="/privacy" target="_blank">Privacy policy</Link>.
            </span>
          </label>
          <button type="submit" className="btn btn--primary btn--lg btn--block" disabled={submitting}>
            {submitting ? 'Creating account…' : 'Create account'}
          </button>
        </form>
      </div>

      <p className="link-row">
        Already have an account? <Link to={asListener ? '/listener-login' : '/login'}>Log in</Link>
      </p>
    </SplitPage>
  );
}

export default Signup;
