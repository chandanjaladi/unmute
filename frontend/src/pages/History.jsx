import { Link } from 'react-router-dom';

// Past sessions. Sessions aren't stored on the server yet, so there is nothing to list.
function History() {
  return (
    <div className="card center">
      <h1 className="page-title">History</h1>
      <i className="fa-solid fa-clock-rotate-left empty-icon" aria-hidden="true" />
      <p>No sessions yet.</p>
      <p className="muted">Your past sessions will show up here once audio calls are live.</p>
      <div className="actions">
        <Link className="button" to="/">Start a session</Link>
      </div>
    </div>
  );
}

export default History;
