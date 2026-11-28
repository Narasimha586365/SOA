/**
 * Small shared UI helpers: status badge, loader and empty state.
 */
import { statusClass } from '../utils/format';

export function StatusBadge({ status }) {
  return <span className={statusClass(status)}>{String(status || '').replace('_', ' ')}</span>;
}

export function Loader({ label = 'Loading...' }) {
  return (
    <div className="loader">
      <span className="spinner" />
      <span>{label}</span>
    </div>
  );
}

export function EmptyState({ emoji = '🍽️', title, message, action }) {
  return (
    <div className="empty-state">
      <span className="empty-state-emoji">{emoji}</span>
      <h3>{title}</h3>
      {message ? <p>{message}</p> : null}
      {action}
    </div>
  );
}

export function Alert({ type = 'error', children }) {
  if (!children) return null;
  return <div className={`alert alert-${type}`}>{children}</div>;
}
