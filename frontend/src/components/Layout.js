import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import Menu from './Menu';

// Every page: menu at the top right, a back arrow everywhere but home.
export default function Layout() {
  const location = useLocation();
  const navigate = useNavigate();
  const isHome = location.pathname === '/';

  // Go back within the app if we came from one of its pages, otherwise home.
  const goBack = () => (window.history.state?.idx > 0 ? navigate(-1) : navigate('/'));

  return (
    <main className="app">
      {!isHome && (
        <button type="button" className="back-btn" aria-label="Back" onClick={goBack}>
          ←
        </button>
      )}
      <Menu />
      <Outlet />
    </main>
  );
}
