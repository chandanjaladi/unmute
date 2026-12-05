import { BrowserRouter as Router, Routes, Route } from 'react-router-dom';
import './App.css';
import { AuthProvider } from './auth/AuthContext';
import RequireAuth from './auth/RequireAuth';
import Home from './pages/Home';
import Login from './pages/Login';
import Signup from './pages/Signup';
import AccountSettings from './pages/AccountSettings';

function App() {
  return (
    <AuthProvider>
      <Router>
        <main className="app">
          <Routes>
            <Route path="/" element={<Home />} />
            <Route path="/login" element={<Login />} />
            <Route path="/signup" element={<Signup />} />
            <Route path="/listener-login" element={<Login role="listener" />} />
            <Route path="/listener-signup" element={<Signup role="listener" />} />
            <Route
              path="/account"
              element={
                <RequireAuth role="listener">
                  <AccountSettings />
                </RequireAuth>
              }
            />
          </Routes>
        </main>
      </Router>
    </AuthProvider>
  );
}

export default App;
