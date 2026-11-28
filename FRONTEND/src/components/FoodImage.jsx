/**
 * Draws the food artwork of a restaurant / dish.
 *
 * The backend sends an optional image URL. When it is missing (default in the development
 * setup) a themed gradient with a food emoji is used, so the UI never shows a broken image
 * and works completely offline.
 */
const THEMES = {
  biryani: { emoji: '🍛', from: '#ff9f43', to: '#ee5253' },
  pizza: { emoji: '🍕', from: '#ffd166', to: '#ef476f' },
  'south-indian': { emoji: '🥘', from: '#06d6a0', to: '#118ab2' },
  burger: { emoji: '🍔', from: '#f4a261', to: '#e76f51' },
  dessert: { emoji: '🍰', from: '#f7b267', to: '#f4845f' },
  default: { emoji: '🍽️', from: '#8e9aaf', to: '#4a4e69' },
};

export default function FoodImage({ keyword, imageUrl, name, size = 'card' }) {
  const theme = THEMES[(keyword || '').toLowerCase()] || THEMES.default;

  if (imageUrl) {
    return (
      <div className={`food-image food-image-${size}`}>
        <img src={imageUrl} alt={name} loading="lazy" />
      </div>
    );
  }

  return (
    <div
      className={`food-image food-image-${size}`}
      style={{ background: `linear-gradient(135deg, ${theme.from}, ${theme.to})` }}
      role="img"
      aria-label={name}
    >
      <span className="food-image-emoji">{theme.emoji}</span>
      <span className="food-image-caption">{name}</span>
    </div>
  );
}
