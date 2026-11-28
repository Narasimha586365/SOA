import { Link } from 'react-router-dom';
import FoodImage from './FoodImage';
import { formatCurrency } from '../utils/format';

/**
 * Restaurant card used on the home page and the restaurant listing page.
 */
export default function RestaurantCard({ restaurant }) {
  return (
    <Link className="restaurant-card" to={`/restaurants/${restaurant.id}`}>
      <FoodImage
        keyword={restaurant.imageKeyword}
        imageUrl={restaurant.imageUrl}
        name={restaurant.name}
      />

      <div className="restaurant-card-body">
        <div className="restaurant-card-heading">
          <h3>{restaurant.name}</h3>
          <span className="rating-pill">★ {Number(restaurant.rating ?? 0).toFixed(1)}</span>
        </div>

        <p className="restaurant-card-tagline">{restaurant.tagline}</p>

        <div className="chip-row">
          <span className="chip">{restaurant.cuisine}</span>
          {restaurant.city ? <span className="chip chip-muted">{restaurant.city}</span> : null}
        </div>

        <div className="restaurant-card-footer">
          <span>⏱ {restaurant.deliveryTimeMinutes ?? '-'} min</span>
          <span>•</span>
          <span>{formatCurrency(restaurant.priceForTwo)} for two</span>
          <span>•</span>
          <span>{restaurant.menuItemCount} items</span>
        </div>
      </div>
    </Link>
  );
}
