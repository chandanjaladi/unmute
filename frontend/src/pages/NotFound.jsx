import { Link } from 'react-router-dom';

function NotFound() {
  return (
    <div className="card center">
      <h1 className="page-title">Page not found</h1>
      <p className="muted">That page doesn't exist, or it has moved.</p>
      <div className="actions">
        <Link className="button" to="/">Go home</Link>
        <Link className="button secondary" to="/help">Help</Link>
      </div>
    </div>
  );
}

export default NotFound;
