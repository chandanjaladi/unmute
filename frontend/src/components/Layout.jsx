import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { Headphones, History, LifeBuoy } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import HelplinePicker from './HelplinePicker';
import Logo from './Logo';

// One bar, always visible: logo goes home, then Help, History (when logged in), and your account.
// Pages that use the wide, two-column layout on desktop. The booking steps stay narrow and focused.
const WIDE_PAGES = ['/', '/help', '/account', '/history', '/listen'];

export default function Layout() {
  const { user, loading } = useAuth();
  const { pathname } = useLocation();

  return (
    <div className="shell">
      <header className="topbar">
        <Link to="/" className="brand" aria-label="Unmute home">
          <Logo />
        </Link>
        <nav className="nav" aria-label="Main">
          <NavLink to="/help" className="nav-link">
            <LifeBuoy size={18} aria-hidden="true" />
            <span className="nav-link__label">Help</span>
          </NavLink>
          {user?.role === 'listener' && (
            <NavLink to="/listen" className="nav-link">
              <Headphones size={18} aria-hidden="true" />
              <span className="nav-link__label">Listen</span>
            </NavLink>
          )}
          {user && (
            <NavLink to="/history" className="nav-link">
              <History size={18} aria-hidden="true" />
              <span className="nav-link__label">History</span>
            </NavLink>
          )}
          {!loading &&
            (user ? (
              <NavLink to="/account" className="nav-link" aria-label={`Account: ${user.name || user.username}`}>
                <span className="avatar" aria-hidden="true">
                  {(user.name || user.username).charAt(0).toUpperCase()}
                </span>
                <span className="nav-link__label">{user.name?.split(' ')[0] || user.username}</span>
              </NavLink>
            ) : (
              <Link to="/login" className="btn btn--secondary btn--sm">
                Log in
              </Link>
            ))}
        </nav>
      </header>

      <main className={`page${WIDE_PAGES.includes(pathname) ? ' page--wide' : ''}`} id="main">
        <Outlet />
      </main>

      <footer className="footer">
        <span>
          In crisis? Call <a href="tel:112">112</a> or Tele‑MANAS <a href="tel:14416">14416</a>
        </span>
        <HelplinePicker placement="up" />
      </footer>
    </div>
  );
}
