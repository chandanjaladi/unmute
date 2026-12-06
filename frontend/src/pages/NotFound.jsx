import { Link } from 'react-router-dom';
import { Compass } from 'lucide-react';

function NotFound() {
  return (
    <div className="card empty">
      <span className="empty__icon"><Compass size={30} aria-hidden="true" /></span>
      <h1 className="title-md">Page not found</h1>
      <p>That page doesn't exist, or it has moved.</p>
      <Link to="/" className="btn btn--primary empty__action">Go home</Link>
    </div>
  );
}

export default NotFound;
