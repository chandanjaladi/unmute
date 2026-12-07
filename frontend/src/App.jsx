import { useCallback, useState } from 'react';
import { BrowserRouter as Router, Navigate, Route, Routes } from 'react-router-dom';
import './App.css';
import { AuthProvider } from './auth/AuthContext';
import RequireAuth from './auth/RequireAuth';
import Intro from './components/Intro';
import Layout from './components/Layout';
import { SessionProvider } from './session/SessionContext';
import AccountSettings from './pages/AccountSettings';
import Help from './pages/Help';
import History from './pages/History';
import Admin from './pages/Admin';
import Earnings from './pages/Earnings';
import ForgotPassword from './pages/ForgotPassword';
import Home from './pages/Home';
import Listen from './pages/Listen';
import ListenSession from './pages/ListenSession';
import Login from './pages/Login';
import NotFound from './pages/NotFound';
import Payment from './pages/Payment';
import Privacy from './pages/Privacy';
import ResetPassword from './pages/ResetPassword';
import Session from './pages/Session';
import Signup from './pages/Signup';
import SpeakerEntry from './pages/SpeakerEntry';
import Terms from './pages/Terms';

// Addresses used by the old server-rendered pages, so old links and bookmarks still land somewhere.
const LEGACY_REDIRECTS = {
  '/index.html': '/',
  '/payment.html': '/payment',
  '/signup.html': '/signup',
  '/login.html': '/login',
  '/help.html': '/help',
  '/connect-session': '/session',
  '/account-settings-listener': '/account',
  '/account-settings-speaker': '/account',
};

/**
 * The whole app: the account and booking state, the intro, and every page's address. The intro plays
 * on every full page load (not when moving between pages inside the app); the app behind it can't be
 * used until it's done.
 *
 * @param {object} props
 * @param {boolean} [props.showIntro=true] - Whether to play the intro; tests turn it off.
 * @returns {import('react').ReactElement} The app.
 */
function App({ showIntro = true }) {
  const [introDone, setIntroDone] = useState(!showIntro);
  /**
   * Called by the intro when it has finished leaving; lets the app be used.
   */
  const finishIntro = useCallback(() => setIntroDone(true), []);

  return (
    <AuthProvider>
      <SessionProvider>
        {!introDone && <Intro onDone={finishIntro} />}
        <div inert={!introDone}>
          <Router>
            <Routes>
              <Route element={<Layout />}>
                {/* Speaker flow: choose -> confirm -> join -> session */}
                <Route path="/" element={<Home />} />
                <Route path="/payment" element={<Payment />} />
                <Route path="/speaker-entry" element={<SpeakerEntry />} />
                <Route path="/session" element={<Session />} />

                {/* Accounts */}
                <Route path="/login" element={<Login />} />
                <Route path="/signup" element={<Signup />} />
                <Route path="/listener-login" element={<Login role="listener" />} />
                <Route path="/listener-signup" element={<Signup role="listener" />} />
                <Route path="/account" element={<RequireAuth><AccountSettings /></RequireAuth>} />
                <Route path="/history" element={<RequireAuth><History /></RequireAuth>} />

                {/* Companions */}
                <Route path="/listen" element={<RequireAuth><Listen /></RequireAuth>} />
                <Route path="/listen/session/:id" element={<RequireAuth><ListenSession /></RequireAuth>} />
                <Route path="/earnings" element={<RequireAuth><Earnings /></RequireAuth>} />

                <Route path="/forgot-password" element={<ForgotPassword />} />
                <Route path="/reset-password" element={<ResetPassword />} />

                {/* Admins: reports and companion applications */}
                <Route path="/admin" element={<RequireAuth><Admin /></RequireAuth>} />

                <Route path="/help" element={<Help />} />
                <Route path="/terms" element={<Terms />} />
                <Route path="/privacy" element={<Privacy />} />

                {Object.entries(LEGACY_REDIRECTS).map(([from, to]) => (
                  <Route key={from} path={from} element={<Navigate to={to} replace />} />
                ))}
                <Route path="*" element={<NotFound />} />
              </Route>
            </Routes>
          </Router>
        </div>
      </SessionProvider>
    </AuthProvider>
  );
}

export default App;
