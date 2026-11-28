import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { restaurantApi } from '../api/restaurantApi';
import { useAuth } from '../context/AuthContext';
import RestaurantCard from '../components/RestaurantCard';

const CATEGORIES = [
  { key: 'Biryani', emoji: '🍛', label: 'Biryani' },
  { key: 'Pizza', emoji: '🍕', label: 'Pizza' },
  { key: 'South Indian', emoji: '🥘', label: 'South Indian' },
  { key: 'Burgers', emoji: '🍔', label: 'Burgers' },
  { key: 'Desserts', emoji: '🍰', label: 'Desserts' },
  { key: 'Beverages', emoji: '🥤', label: 'Drinks' },
];

export default function Home() {
  const { isAuthenticated, user } = useAuth();
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [featured, setFeatured] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!isAuthenticated) {
      setFeatured([]);
      return undefined;
    }
    let cancelled = false;
    setLoading(true);
    restaurantApi
      .list()
      .then((data) => {
        if (!cancelled) setFeatured(data.slice(0, 4));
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
  }, [isAuthenticated]);

  const handleSearch = (event) => {
    event.preventDefault();
    navigate(`/restaurants${search.trim() ? `?search=${encodeURIComponent(search.trim())}` : ''}`);
  };

  return (
    <div className="home">
      <section className="hero">
        <div className="container hero-inner">
          <div className="hero-copy">
            <span className="hero-badge">Demand-driven food delivery</span>
            <h1>
              Your favourite food, <span>delivered fast</span>
            </h1>
            <p>
              DemandBite connects you to the best kitchens around you. Browse live menus, place an order
              and follow it through payment until it is confirmed.
            </p>

            <form className="hero-search" onSubmit={handleSearch}>
              <input
                type="text"
                placeholder="Search for biryani, pizza, dosa..."
                value={search}
                onChange={(event) => setSearch(event.target.value)}
              />
              <button type="submit" className="btn btn-primary">
                Search
              </button>
            </form>

            <div className="hero-stats">
              <div>
                <strong>4</strong>
                <span>partner kitchens</span>
              </div>
              <div>
                <strong>25 min</strong>
                <span>average delivery</span>
              </div>
            </div>
          </div>

          <div className="hero-art" aria-hidden="true">
            <div className="hero-plate hero-plate-1">🍛</div>
            <div className="hero-plate hero-plate-2">🍕</div>
            <div className="hero-plate hero-plate-3">🍔</div>
            <div className="hero-plate hero-plate-4">🥘</div>
          </div>
        </div>
      </section>

      <section className="container section">
        <div className="section-heading">
          <h2>What are you craving?</h2>
          <p>Pick a category and we will show you the kitchens that serve it.</p>
        </div>
        <div className="category-grid">
          {CATEGORIES.map((category) => (
            <button
              key={category.key}
              type="button"
              className="category-tile"
              onClick={() => navigate(`/restaurants?search=${encodeURIComponent(category.key)}`)}
            >
              <span>{category.emoji}</span>
              {category.label}
            </button>
          ))}
        </div>
      </section>

      <section className="container section">
        <div className="section-heading">
          <h2>{isAuthenticated ? `Welcome back, ${user?.name || 'foodie'}!` : 'Popular near you'}</h2>
          <p>
            {isAuthenticated
              ? 'These are the kitchens currently open on DemandBite.'
              : 'Login to see live menus from our partner kitchens.'}
          </p>
        </div>

        {!isAuthenticated ? (
          <div className="cta-card">
            <div>
              <h3>Login to start ordering</h3>
              <p>
                Register an account or use the demo login to browse live menus from our partner kitchens
                and place your first order.
              </p>
            </div>
            <div className="cta-actions">
              <Link className="btn btn-primary" to="/login">
                Login
              </Link>
              <Link className="btn btn-outline" to="/register">
                Create account
              </Link>
            </div>
          </div>
        ) : (
          <>
            {error ? <div className="alert alert-error">{error}</div> : null}
            {loading ? (
              <div className="loader">
                <span className="spinner" />
                Loading restaurants...
              </div>
            ) : null}
            <div className="restaurant-grid">
              {featured.map((restaurant) => (
                <RestaurantCard key={restaurant.id} restaurant={restaurant} />
              ))}
            </div>
            <div className="section-footer">
              <Link className="btn btn-outline" to="/restaurants">
                View all restaurants
              </Link>
            </div>
          </>
        )}
      </section>

      <section className="container section">
        <div className="section-heading">
          <h2>How a DemandBite order flows</h2>
          <p>From login to a confirmed order in four simple steps.</p>
        </div>
        <div className="steps-grid">
          <div className="step-card">
            <span className="step-number">01</span>
            <h3>Login</h3>
            <p>AUTH-SERVICE verifies your credentials and returns a signed JWT.</p>
          </div>
          <div className="step-card">
            <span className="step-number">02</span>
            <h3>Browse</h3>
            <p>RESTAURANT-SERVICE serves the live menu through the API Gateway.</p>
          </div>
          <div className="step-card">
            <span className="step-number">03</span>
            <h3>Order</h3>
            <p>ORDER-SERVICE saves the order and calls PAYMENT-SERVICE via Eureka.</p>
          </div>
          <div className="step-card">
            <span className="step-number">04</span>
            <h3>Track</h3>
            <p>The order moves from PENDING to PAID and finally CONFIRMED.</p>
          </div>
        </div>
      </section>

    </div>
  );
}
