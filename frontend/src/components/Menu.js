import { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

// The hamburger button and the slide-in menu panel from the original home page.
export default function Menu() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [open, setOpen] = useState(false);
  const panelRef = useRef(null);
  const buttonRef = useRef(null);

  // Close when the page changes.
  useEffect(() => setOpen(false), [location.pathname]);

  // Close on Escape or a click outside the panel.
  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => e.key === 'Escape' && setOpen(false);
    const onClick = (e) => {
      if (!panelRef.current?.contains(e.target) && !buttonRef.current?.contains(e.target)) setOpen(false);
    };
    document.addEventListener('keydown', onKey);
    document.addEventListener('mousedown', onClick);
    return () => {
      document.removeEventListener('keydown', onKey);
      document.removeEventListener('mousedown', onClick);
    };
  }, [open]);

  const go = (path) => () => navigate(path);
  const handleLogout = async () => {
    await logout();
    setOpen(false);
    navigate('/');
  };

  const items = user
    ? [
        { icon: 'fa-user', label: 'Account settings', onClick: go('/account') },
        { icon: 'fa-clock-rotate-left', label: 'History', onClick: go('/history') },
        ...(user.role === 'listener'
          ? []
          : [{ icon: 'fa-headphones', label: 'Become a listener', onClick: go('/listener-signup') }]),
        { icon: 'fa-right-from-bracket', label: 'Log out', onClick: handleLogout },
      ]
    : [
        { icon: 'fa-right-to-bracket', label: 'Log in', onClick: go('/login') },
        { icon: 'fa-user-plus', label: 'Sign up', onClick: go('/signup') },
        { icon: 'fa-headphones', label: 'Become a listener', onClick: go('/listener-login') },
      ];

  return (
    <>
      <button
        ref={buttonRef}
        type="button"
        className="hamburger"
        aria-label="Menu"
        aria-expanded={open}
        aria-controls="menu-panel"
        onClick={() => setOpen((o) => !o)}
      >
        <span />
        <span />
        <span />
      </button>

      <nav id="menu-panel" ref={panelRef} className={`panel${open ? ' panel-open' : ''}`} aria-hidden={!open}
           aria-label="Menu">
        <button type="button" className="panel-close" aria-label="Close menu" onClick={() => setOpen(false)}
                tabIndex={open ? 0 : -1}>
          ←
        </button>
        <div className="panel-header">
          <h3>Menu</h3>
          {user && <p className="muted left">Signed in as {user.username}</p>}
        </div>
        {[
          { icon: 'fa-house', label: 'Home', onClick: go('/') },
          ...items,
          { icon: 'fa-circle-question', label: 'Help', onClick: go('/help') },
        ].map((item) => (
          <button key={item.label} type="button" className="settings-item" onClick={item.onClick}
                  tabIndex={open ? 0 : -1}>
            <i className={`fa-solid ${item.icon}`} aria-hidden="true" />
            <span>{item.label}</span>
          </button>
        ))}
      </nav>
    </>
  );
}
