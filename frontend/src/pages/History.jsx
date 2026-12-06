import { Link } from 'react-router-dom';
import { History as HistoryIcon } from 'lucide-react';

// Past sessions. Sessions aren't stored on the server yet, so there is nothing to list.
function History() {
  return (
    <div className="card empty">
      <span className="empty__icon"><HistoryIcon size={30} aria-hidden="true" /></span>
      <h1 className="title-md">No sessions yet</h1>
      <p>Your past sessions will appear here once voice calls are live.</p>
      <Link to="/" className="btn btn--primary empty__action">Start a session</Link>
    </div>
  );
}

export default History;
