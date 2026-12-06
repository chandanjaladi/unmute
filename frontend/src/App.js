import { BrowserRouter as Router, Navigate, Route, Routes } from 'react-router-dom';
import './App.css';
import { AuthProvider } from './auth/AuthContext';
import RequireAuth from './auth/RequireAuth';
import Layout from './components/Layout';
import { SessionProvider } from './session/SessionContext';
import AccountSettings from './pages/AccountSettings';
import Help from './pages/Help';
import History from './pages/History';
import Home from './pages/Home';
import Login from './pages/Login';
import NotFound from './pages/NotFound';
import Payment from './pages/Payment';
import Session from './pages/Session';
import Signup from './pages/Signup';
import SpeakerEntry from './pages/SpeakerEntry';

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

function App() {
  return (
    <AuthProvider>
      <SessionProvider>
        <Router>
          <Routes>
            <Route element={<Layout />}>
              {/* Speaker flow: home -> payment -> speaker entry -> session */}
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

              <Route path="/help" element={<Help />} />

              {Object.entries(LEGACY_REDIRECTS).map(([from, to]) => (
                <Route key={from} path={from} element={<Navigate to={to} replace />} />
              ))}
              <Route path="*" element={<NotFound />} />
            </Route>
          </Routes>
        </Router>
      </SessionProvider>
    </AuthProvider>
  );
}

export default App;
