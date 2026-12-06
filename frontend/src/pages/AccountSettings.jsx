import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ChevronRight, Headphones, History, LogOut } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import Alert from '../components/Alert';

// Your account: profile, quick links, log out. Only reachable through <RequireAuth>.
function AccountSettings() {
  const { user, updateProfile, logout } = useAuth();
  const navigate = useNavigate();
  const [name, setName] = useState(user.name || '');
  const [email, setEmail] = useState(user.email || '');
  const [status, setStatus] = useState(null);
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setStatus(null);
    setSaving(true);
    try {
      await updateProfile({ name: name.trim(), email: email.trim() });
      setStatus({ tone: 'success', message: 'Saved.' });
    } catch (err) {
      setStatus({ tone: 'error', message: err.message });
    } finally {
      setSaving(false);
    }
  };

  const handleLogout = async () => {
    await logout();
    navigate('/');
  };

  return (
    <>
      <div className="profile">
        <span className="avatar avatar--lg" aria-hidden="true">
          {(user.name || user.username).charAt(0).toUpperCase()}
        </span>
        <div>
          <h1 className="title-md">{user.name || user.username}</h1>
          <p className="muted">@{user.username} · {user.role === 'listener' ? 'Listener' : 'Speaker'}</p>
        </div>
      </div>

      <form className="card stack" onSubmit={handleSubmit}>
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

      <div className="list">
        <Link to="/history" className="list-link">
          <History size={18} aria-hidden="true" /> History <ChevronRight className="list-link__chevron" size={18} aria-hidden="true" />
        </Link>
        {user.role !== 'listener' && (
          <Link to="/listener-signup" className="list-link">
            <Headphones size={18} aria-hidden="true" /> Become a listener <ChevronRight className="list-link__chevron" size={18} aria-hidden="true" />
          </Link>
        )}
        <button type="button" className="list-link list-link--danger" onClick={handleLogout}>
          <LogOut size={18} aria-hidden="true" /> Log out
        </button>
      </div>
    </>
  );
}

export default AccountSettings;
