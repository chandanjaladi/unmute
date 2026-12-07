import { useEffect, useRef } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { Headphones, History, LifeBuoy, ShieldCheck, Wallet } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { CrisisLine, useHelpline } from './CrisisNumbers';
import HelplinePicker from './HelplinePicker';
import NotificationBell from './NotificationBell';
import Logo from './Logo';

/**
 * Whether a path is a live session screen. Those stay narrow on purpose: room to think, and nothing
 * but the timer. Every other page uses the wide, two-column layout on desktop.
 *
 * @param {string} path - The current path.
 * @returns {boolean} True for /session and /listen/session/:id.
 */
const isSessionScreen = (path) => path === '/session' || path.startsWith('/listen/session/');

/**
 * The frame around every page: the top bar (logo, Help, the companion links, History, the bell and
 * your account), the page itself, and the footer with crisis numbers for where you are.
 *
 * @returns {import('react').ReactElement} The frame, with the current page inside.
 */
export default function Layout() {
  const { user, loading } = useAuth();
  const { pathname } = useLocation();
  const helpline = useHelpline();
  const mainRef = useRef(null);
  const firstPage = useRef(true);

  // After moving to another page, put focus on the new page so keyboard and screen reader users start
  // there instead of on the link they used. Not on the first page load.
  useEffect(() => {
    if (firstPage.current) {
      firstPage.current = false;
      return;
    }
    mainRef.current?.focus({ preventScroll: true });
    window.scrollTo?.(0, 0);
  }, [pathname]);

  return (
    <div className="shell">
      <a href="#main" className="skip-link">Skip to content</a>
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
          {user?.admin && (
            <NavLink to="/admin" className="nav-link">
              <ShieldCheck size={18} aria-hidden="true" />
              <span className="nav-link__label">Review</span>
            </NavLink>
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

      <main className={`page${isSessionScreen(pathname) ? '' : ' page--wide'}`} id="main" ref={mainRef} tabIndex={-1}>
        <Outlet />
      </main>

      <footer className="footer">
        <div className="footer__crisis">
          <CrisisLine />
          <HelplinePicker placement="up" label={helpline ? 'Other countries' : 'Find a helpline'} />
        </div>
        <nav className="footer__links" aria-label="Legal">
          <Link to="/terms">Terms</Link>
          <Link to="/privacy">Privacy</Link>
        </nav>
      </footer>
    </div>
  );
}
