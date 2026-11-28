import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { restaurantApi } from '../api/restaurantApi';
import RestaurantCard from '../components/RestaurantCard';
import { EmptyState, Loader } from '../components/ui';

const CUISINE_FILTERS = ['', 'Biryani', 'Pizza', 'South Indian', 'Burgers', 'Desserts', 'Beverages'];

/**
 * Restaurant listing page - reads from RESTAURANT-SERVICE through the API Gateway and
 * supports a search box plus quick cuisine filters.
 */
export default function Restaurants() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [searchInput, setSearchInput] = useState(searchParams.get('search') || '');
  const [cuisine, setCuisine] = useState('');
  const [restaurants, setRestaurants] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const search = searchParams.get('search') || '';

  const loadRestaurants = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await restaurantApi.list({ search, cuisine });
      setRestaurants(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [search, cuisine]);

  useEffect(() => {
    loadRestaurants();
  }, [loadRestaurants]);

  const applySearch = (event) => {
    event.preventDefault();
    const next = new URLSearchParams();
    if (searchInput.trim()) next.set('search', searchInput.trim());
    setSearchParams(next);
  };

  return (
    <div className="container section">
      <div className="page-heading">
        <div>
          <h1>Restaurants</h1>
          <p>{restaurants.length} kitchens available near you</p>
        </div>

        <form className="search-form" onSubmit={applySearch}>
          <input
            type="text"
            placeholder="Search restaurants or cuisines"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
          />
          <button type="submit" className="btn btn-primary">
            Search
          </button>
        </form>
      </div>

      <div className="filter-row">
        {CUISINE_FILTERS.map((option) => (
          <button
            key={option || 'all'}
            type="button"
            className={`filter-chip ${cuisine === option ? 'active' : ''}`}
            onClick={() => setCuisine(option)}
          >
            {option || 'All'}
          </button>
        ))}
      </div>

      {error ? <div className="alert alert-error">{error}</div> : null}
      {loading ? <Loader label="Loading restaurants..." /> : null}

      {!loading && !error && restaurants.length === 0 ? (
        <EmptyState
          emoji="🔍"
          title="No restaurants matched your search"
          message="Try a different keyword or clear the filters."
        />
      ) : null}

      <div className="restaurant-grid">
        {restaurants.map((restaurant) => (
          <RestaurantCard key={restaurant.id} restaurant={restaurant} />
        ))}
      </div>
    </div>
  );
}
