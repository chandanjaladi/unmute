import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ChevronRight, Headphones, History, LogOut } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';

/**
 * The saving state of a form: whether it's saving, and the success or error message to show.
 *
 * @returns {{status: {tone: 'success' | 'error', message: string} | null, setStatus: Function, saving: boolean,
 *   submit: (action: () => Promise<any>, successMessage: string) => Promise<boolean>}} The state, and
 *   `submit`, which runs a save and records how it went.
 */
function useFormStatus() {
  const [status, setStatus] = useState(null);
  const [saving, setSaving] = useState(false);
  /**
   * Runs a save, showing "saving" meanwhile and then the outcome.
   *
   * @param {() => Promise<any>} action - The save to run.
   * @param {string} successMessage - What to show if it works.
   * @returns {Promise<boolean>} True if it worked.
   */
  const submit = async (action, successMessage) => {
    setStatus(null);
    setSaving(true);
    try {
      await action();
      setStatus({ tone: 'success', message: successMessage });
      return true;
    } catch (err) {
      setStatus({ tone: 'error', message: err.message });
      return false;
    } finally {
      setSaving(false);
    }
  };
  return { status, setStatus, saving, submit };
}

/**
 * The form for changing your own name and email.
 *
 * @returns {import('react').ReactElement} The form.
 */
function ProfileForm() {
  const { user, updateProfile } = useAuth();
  const [name, setName] = useState(user.name || '');
  const [email, setEmail] = useState(user.email || '');
  const { status, saving, submit } = useFormStatus();

  /**
   * Saves the name and email.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   */
  const handleSubmit = (e) => {
    e.preventDefault();
    submit(() => updateProfile({ name: name.trim(), email: email.trim() }), 'Saved.');
  };

  return (
    <form className="card stack" onSubmit={handleSubmit} aria-labelledby="profile-heading">
      <h2 className="card__title" id="profile-heading">Profile</h2>
      {status && <Alert tone={status.tone}>{status.message}</Alert>}
      <div className="field">
        <label className="field__label" htmlFor="name">Name</label>
        <input id="name" className="input" type="text" value={name} maxLength={100} required
               onChange={(e) => setName(e.target.value)} />
      </div>
      <div className="field">
        <label className="field__label" htmlFor="email">Email</label>
        <input id="email" className="input" type="email" value={email} required
               onChange={(e) => setEmail(e.target.value)} />
      </div>
      <button type="submit" className="btn btn--primary btn--block" disabled={saving}>
        {saving ? 'Saving…' : 'Save changes'}
      </button>
    </form>
  );
}

/**
 * The form for changing your password: the current one, then the new one twice. Clears itself once
 * the password has changed.
 *
 * @returns {import('react').ReactElement} The form.
 */
function PasswordForm() {
  const { changePassword } = useAuth();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [repeat, setRepeat] = useState('');
  const { status, setStatus, saving, submit } = useFormStatus();

  /**
   * Checks the two new passwords match, then changes the password.
   *
   * @param {import('react').FormEvent} e - The form's submit event.
   * @returns {Promise<void>} Resolves once done.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();
    if (next !== repeat) {
      setStatus({ tone: 'error', message: "The new passwords don't match." });
      return;
    }
    if (await submit(() => changePassword(current, next), 'Password updated.')) {
      setCurrent('');
      setNext('');
      setRepeat('');
    }
  };

  return (
    <form className="card stack" onSubmit={handleSubmit} aria-labelledby="password-heading">
      <h2 className="card__title" id="password-heading">Password</h2>
      {status && <Alert tone={status.tone}>{status.message}</Alert>}
      <div className="field">
        <label className="field__label" htmlFor="current-password">Current password</label>
        <input id="current-password" className="input" type="password" autoComplete="current-password"
               value={current} required onChange={(e) => setCurrent(e.target.value)} />
      </div>
      <div className="field">
        <label className="field__label" htmlFor="new-password">New password</label>
        <input id="new-password" className="input" type="password" autoComplete="new-password" value={next}
               minLength={8} maxLength={72} required aria-describedby="new-password-hint"
               onChange={(e) => setNext(e.target.value)} />
        <span className="field__hint" id="new-password-hint">At least 8 characters.</span>
      </div>
      <div className="field">
        <label className="field__label" htmlFor="repeat-password">Confirm new password</label>
        <input id="repeat-password" className="input" type="password" autoComplete="new-password" value={repeat}
               minLength={8} maxLength={72} required onChange={(e) => setRepeat(e.target.value)} />
      </div>
      <button type="submit" className="btn btn--secondary btn--block" disabled={saving}>
        {saving ? 'Updating…' : 'Update password'}
      </button>
    </form>
  );
}

/**
 * Your account: who you are, links to History (and becoming a companion), logging out, and the
 * profile and password forms. Only reachable through RequireAuth.
 *
 * @returns {import('react').ReactElement} The account page.
 */
function AccountSettings() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  /**
   * Logs out and goes home.
   *
   * @returns {Promise<void>} Resolves once done.
   */
  const handleLogout = async () => {
    await logout();
    navigate('/');
  };

  return (
    <div className="wide split split--account">
      <div className="split__intro">
        <div className="profile">
          <span className="avatar avatar--lg" aria-hidden="true">
            {(user.name || user.username).charAt(0).toUpperCase()}
          </span>
          <div>
            <h1 className="title-md">{user.name || user.username}</h1>
            <p className="muted">@{user.username} · {user.role === 'listener' ? 'Companion' : 'Member'}</p>
          </div>
        </div>

        <div className="list">
          <Link to="/history" className="list-link">
            <History size={18} aria-hidden="true" /> History <ChevronRight className="list-link__chevron" size={18} aria-hidden="true" />
          </Link>
          {user.role !== 'listener' && (
            <Link to="/listener-signup" className="list-link">
              <Headphones size={18} aria-hidden="true" /> Become a companion <ChevronRight className="list-link__chevron" size={18} aria-hidden="true" />
            </Link>
          )}
          <button type="button" className="list-link list-link--danger" onClick={handleLogout}>
            <LogOut size={18} aria-hidden="true" /> Log out
          </button>
        </div>
      </div>

      <div className="split__main stack">
        <ProfileForm />
        <PasswordForm />
      </div>
    </div>
  );
}

export default AccountSettings;
