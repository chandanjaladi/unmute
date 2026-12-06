import { useState } from 'react';
import { useAuth } from '../auth/AuthContext';

// Profile for any logged-in user, speaker or listener. Only reachable through <RequireAuth>.
function AccountSettings() {
  const { user, updateProfile } = useAuth();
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
      setStatus({ ok: true, message: 'Saved.' });
    } catch (err) {
      setStatus({ ok: false, message: err.message });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="card">
      <h1 className="page-title">Account settings</h1>
      <p className="muted">
        {user.username} · {user.role === 'listener' ? 'Listener' : 'Speaker'}
      </p>
      {status && (
        <p className={status.ok ? 'notice' : 'error'} role={status.ok ? 'status' : 'alert'}>
          {status.message}
        </p>
      )}
      <form onSubmit={handleSubmit}>
        <label>
          Name
          <input type="text" value={name} onChange={(e) => setName(e.target.value)} maxLength={100} required />
        </label>
        <label>
          Email
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>
        <button type="submit" disabled={saving}>{saving ? 'Saving…' : 'Save'}</button>
      </form>
    </div>
  );
}

export default AccountSettings;
