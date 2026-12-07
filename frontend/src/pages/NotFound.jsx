import { Link } from 'react-router-dom';
import { ChevronRight, Compass, Home, LifeBuoy, MessageCircle } from 'lucide-react';
import SplitPage from '../components/SplitPage';

/**
 * Shown for any address the app doesn't know, with links to likely places.
 *
 * @returns {import('react').ReactElement} The not-found page.
 */
function NotFound() {
  return (
    <SplitPage
      aside={
        <header className="page-head page-head--start">
          <span className="empty__icon"><Compass size={30} aria-hidden="true" /></span>
          <h1>Page not found</h1>
          <p>That page doesn't exist, or it has moved. These might be what you were after.</p>
        </header>
      }
    >
      <nav className="list" aria-label="Places to go">
        <Link to="/" className="list-link">
          <Home size={18} aria-hidden="true" /> Home <ChevronRight className="list-link__chevron" size={18} aria-hidden="true" />
        </Link>
        <Link to="/" className="list-link">
          <MessageCircle size={18} aria-hidden="true" /> Start a session <ChevronRight className="list-link__chevron" size={18} aria-hidden="true" />
        </Link>
        <Link to="/help" className="list-link">
          <LifeBuoy size={18} aria-hidden="true" /> Help and crisis numbers <ChevronRight className="list-link__chevron" size={18} aria-hidden="true" />
        </Link>
      </nav>
    </SplitPage>
  );
}

export default NotFound;
