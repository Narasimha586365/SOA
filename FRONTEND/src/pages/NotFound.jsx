import { Link } from 'react-router-dom';

export default function NotFound() {
  return (
    <div className="container section">
      <div className="empty-state">
        <span className="empty-state-emoji">🧭</span>
        <h3>Page not found</h3>
        <p>The page you were looking for does not exist on DemandBite.</p>
        <Link className="btn btn-primary" to="/">
          Back to home
        </Link>
      </div>
    </div>
  );
}
