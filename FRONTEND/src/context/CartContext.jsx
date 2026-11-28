import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';

/**
 * Cart state - one cart can only contain dishes from a single restaurant (like every real
 * food delivery app). The cart is kept in localStorage so a page refresh does not lose it.
 */
const CartContext = createContext(null);
const CART_STORAGE_KEY = 'demandbite.cart';

const EMPTY_CART = { restaurantId: null, restaurantName: '', items: [] };

export function CartProvider({ children }) {
  const [cart, setCart] = useState(() => {
    const raw = localStorage.getItem(CART_STORAGE_KEY);
    if (!raw) return EMPTY_CART;
    try {
      const parsed = JSON.parse(raw);
      return { ...EMPTY_CART, ...parsed };
    } catch {
      return EMPTY_CART;
    }
  });

  useEffect(() => {
    localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(cart));
  }, [cart]);

  /** Adds a dish. Returns false when the cart already contains another restaurant. */
  const addItem = useCallback((restaurant, item) => {
    let accepted = true;

    setCart((current) => {
      const differentRestaurant =
        current.restaurantId && current.restaurantId !== restaurant.id && current.items.length > 0;

      if (differentRestaurant) {
        accepted = false;
        return current;
      }

      const existing = current.items.find((entry) => entry.id === item.id);
      const items = existing
        ? current.items.map((entry) =>
            entry.id === item.id ? { ...entry, quantity: entry.quantity + 1 } : entry,
          )
        : [
            ...current.items,
            {
              id: item.id,
              name: item.name,
              price: Number(item.price),
              vegetarian: item.vegetarian,
              quantity: 1,
            },
          ];

      return { restaurantId: restaurant.id, restaurantName: restaurant.name, items };
    });

    return accepted;
  }, []);

  const replaceCart = useCallback((restaurant, item) => {
    setCart({
      restaurantId: restaurant.id,
      restaurantName: restaurant.name,
      items: [
        {
          id: item.id,
          name: item.name,
          price: Number(item.price),
          vegetarian: item.vegetarian,
          quantity: 1,
        },
      ],
    });
  }, []);

  const updateQuantity = useCallback((itemId, quantity) => {
    setCart((current) => ({
      ...current,
      items:
        quantity <= 0
          ? current.items.filter((entry) => entry.id !== itemId)
          : current.items.map((entry) => (entry.id === itemId ? { ...entry, quantity } : entry)),
    }));
  }, []);

  const removeItem = useCallback((itemId) => {
    setCart((current) => ({
      ...current,
      items: current.items.filter((entry) => entry.id !== itemId),
    }));
  }, []);

  const clearCart = useCallback(() => setCart(EMPTY_CART), []);

  const itemCount = useMemo(
    () => cart.items.reduce((total, entry) => total + entry.quantity, 0),
    [cart.items],
  );

  const subtotal = useMemo(
    () => cart.items.reduce((total, entry) => total + entry.price * entry.quantity, 0),
    [cart.items],
  );

  const value = useMemo(
    () => ({
      restaurantId: cart.restaurantId,
      restaurantName: cart.restaurantName,
      items: cart.items,
      itemCount,
      subtotal,
      addItem,
      replaceCart,
      updateQuantity,
      removeItem,
      clearCart,
    }),
    [cart, itemCount, subtotal, addItem, replaceCart, updateQuantity, removeItem, clearCart],
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart() {
  const context = useContext(CartContext);
  if (!context) {
    throw new Error('useCart() must be used inside a <CartProvider>');
  }
  return context;
}
