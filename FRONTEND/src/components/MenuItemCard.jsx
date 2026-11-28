import { formatCurrency } from '../utils/format';

/**
 * One dish row on the restaurant menu page.
 */
export default function MenuItemCard({ item, onAdd }) {
  return (
    <article className="menu-item">
      <div className="menu-item-main">
        <span className={item.vegetarian ? 'veg-dot veg' : 'veg-dot non-veg'} title={item.vegetarian ? 'Vegetarian' : 'Non vegetarian'} />
        <div>
          <h4>{item.name}</h4>
          <p className="menu-item-description">{item.description}</p>
          <div className="menu-item-meta">
            <strong>{formatCurrency(item.price)}</strong>
            <span className="chip chip-muted">{String(item.category).replace('_', ' ').toLowerCase()}</span>
            {!item.available ? <span className="chip chip-danger">Unavailable</span> : null}
          </div>
        </div>
      </div>

      <button
        type="button"
        className="btn btn-outline btn-sm"
        onClick={() => onAdd(item)}
        disabled={!item.available}
      >
        {item.available ? 'Add +' : 'Sold out'}
      </button>
    </article>
  );
}
