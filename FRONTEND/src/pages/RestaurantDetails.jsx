import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { restaurantApi } from '../api/restaurantApi';
import { useCart } from '../context/CartContext';
import FoodImage from '../components/FoodImage';
import MenuItemCard from '../components/MenuItemCard';
import { Alert, EmptyState, Loader } from '../components/ui';
import { formatCurrency } from '../utils/format';

/**
 * Restaurant details / menu page. Dishes are grouped by category and can be added to the cart.
 */
export default function RestaurantDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { addItem, replaceCart, itemCount, subtotal } = useCart();

  const [restaurant, setRestaurant] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [pendingItem, setPendingItem] = useState(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');
    restaurantApi
      .getById(id)
      .then((data) => {
        if (!cancelled) setRestaurant(data);
      })
      .catch((err) => {
        if (!cancelled) setError(err.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [id]);

  const groupedMenu = useMemo(() => {
    if (!restaurant?.menu) return [];
    const groups = new Map();
    restaurant.menu.forEach((item) => {
      const key = String(item.category || 'MAIN COURSE').replace('_', ' ');
      if (!groups.has(key)) groups.set(key, []);
      groups.get(key).push(item);
    });
    return Array.from(groups.entries());
  }, [restaurant]);

  const handleAdd = (item) => {
    const accepted = addItem({ id: restaurant.id, name: restaurant.name }, item);
    if (!accepted) {
      setPendingItem(item);
      return;
    }
    setNotice(`${item.name} added to your cart`);
  };

  if (loading) {
    return (
      <div className="container section">
        <Loader label="Loading menu..." />
      </div>
    );
  }

  if (error) {
    return (
      <div className="container section">
        <Alert type="error">{error}</Alert>
        <Link className="btn btn-outline" to="/restaurants">
          Back to restaurants
        </Link>
      </div>
    );
  }

  if (!restaurant) {
    return (
      <div className="container section">
        <EmptyState emoji="🍽️" title="Restaurant not found" />
      </div>
    );
  }

  return (
    <div className="container section">
      <Link className="link-back" to="/restaurants">
        Back to restaurants
      </Link>

      <header className="restaurant-hero">
        <FoodImage
          keyword={restaurant.imageKeyword}
          imageUrl={restaurant.imageUrl}
          name={restaurant.name}
          size="hero"
        />
        <div className="restaurant-hero-info">
          <h1>{restaurant.name}</h1>
          <p className="restaurant-hero-tagline">{restaurant.tagline}</p>
          <div className="chip-row">
            <span className="chip">{restaurant.cuisine}</span>
            <span className="chip chip-muted">★ {Number(restaurant.rating ?? 0).toFixed(1)}</span>
            <span className="chip chip-muted">⏱ {restaurant.deliveryTimeMinutes} min</span>
            <span className="chip chip-muted">{formatCurrency(restaurant.priceForTwo)} for two</span>
          </div>
          <p className="restaurant-hero-address">
            {restaurant.addressLine}
            {restaurant.city ? `, ${restaurant.city}` : ''} · {restaurant.phone}
          </p>
          <p className="restaurant-hero-description">{restaurant.description}</p>
        </div>
      </header>

      {notice ? <Alert type="success">{notice}</Alert> : null}

      {pendingItem ? (
        <div className="alert alert-warning">
          <div>
            Your cart already contains items from another kitchen. Start a new cart with{' '}
            <strong>{pendingItem.name}</strong>?
          </div>
          <div className="alert-actions">
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => {
                replaceCart({ id: restaurant.id, name: restaurant.name }, pendingItem);
                setNotice(`${pendingItem.name} added to your cart`);
                setPendingItem(null);
              }}
            >
              Start new cart
            </button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setPendingItem(null)}>
              Cancel
            </button>
          </div>
        </div>
      ) : null}

      <div className="menu-layout">
        <div className="menu-list">
          {groupedMenu.map(([category, items]) => (
            <section key={category} className="menu-group">
              <h2>{category}</h2>
              {items.map((item) => (
                <MenuItemCard key={item.id} item={item} onAdd={handleAdd} />
              ))}
            </section>
          ))}
        </div>

        <aside className="cart-summary-card">
          <h3>Your cart</h3>
          {itemCount === 0 ? (
            <p className="muted">Your cart is empty. Add a dish to get started.</p>
          ) : (
            <>
              <p className="muted">
                {itemCount} item{itemCount > 1 ? 's' : ''} from {restaurant.name}
              </p>
              <div className="summary-row">
                <span>Item total</span>
                <strong>{formatCurrency(subtotal)}</strong>
              </div>
              <div className="summary-row">
                <span>Delivery</span>
                <strong>Free</strong>
              </div>
              <div className="summary-row total">
                <span>To pay</span>
                <strong>{formatCurrency(subtotal)}</strong>
              </div>
              <button type="button" className="btn btn-primary btn-block" onClick={() => navigate('/cart')}>
                Go to checkout
              </button>
            </>
          )}
        </aside>
      </div>

    </div>
  );
}
