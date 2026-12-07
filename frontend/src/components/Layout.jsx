import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { Headphones, History, LifeBuoy, Wallet } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { CrisisLine, useHelpline } from './CrisisNumbers';
import HelplinePicker from './HelplinePicker';
import NotificationBell from './NotificationBell';
import Logo from './Logo';

// One bar, always visible: logo goes home, then Help, History (when logged in), and your account.
// Every page uses the wide, two-column layout on desktop except the live session screens, which
// stay narrow on purpose: room to think, and nothing but the timer.
const isSessionScreen = (path) => path === '/session' || path.startsWith('/listen/session/');

export default function Layout() {
  const { user, loading } = useAuth();
  const { pathname } = useLocation();
  const helpline = useHelpline();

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
            <>
              <NavLink to="/listen" className="nav-link">
                <Headphones size={18} aria-hidden="true" />
                <span className="nav-link__label">Listen</span>
              </NavLink>
              <NavLink to="/earnings" className="nav-link">
                <Wallet size={18} aria-hidden="true" />
                <span className="nav-link__label">Earnings</span>
              </NavLink>
            </>
          )}
          {user && (
            <NavLink to="/history" className="nav-link">
              <History size={18} aria-hidden="true" />
              <span className="nav-link__label">History</span>
            </NavLink>
          )}
          {user?.role === 'listener' && <NotificationBell />}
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

      <main className={`page${isSessionScreen(pathname) ? '' : ' page--wide'}`} id="main">
        <Outlet />
      </main>

      <footer className="footer">
        <CrisisLine />
        <HelplinePicker placement="up" label={helpline ? 'Other countries' : 'Find a helpline'} />
      </footer>
    </div>
  );
}
