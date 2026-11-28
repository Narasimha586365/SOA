import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { orderApi } from '../api/orderApi';
import { useCart } from '../context/CartContext';
import { Alert, StatusBadge } from '../components/ui';
import { formatCurrency } from '../utils/format';

const PAYMENT_METHODS = [
  { value: 'CARD', label: 'Credit / Debit card' },
  { value: 'UPI', label: 'UPI' },
  { value: 'NETBANKING', label: 'Net banking' },
  { value: 'WALLET', label: 'DemandBite wallet' },
  { value: 'COD', label: 'Cash on delivery' },
];

/**
 * Cart + checkout page.
 *
 * Placing the order posts to ORDER-SERVICE (through the API Gateway). The backend then calls
 * PAYMENT-SERVICE and returns the final order status, which is shown in the confirmation card.
 */
export default function Cart() {
  const navigate = useNavigate();
  const { items, restaurantId, restaurantName, subtotal, itemCount, updateQuantity, removeItem, clearCart } =
    useCart();

  const [address, setAddress] = useState('Flat 402, Aparna Cyber Life, Nallagandla, Hyderabad');
  const [paymentMethod, setPaymentMethod] = useState('CARD');
  const [error, setError] = useState('');
  const [addressError, setAddressError] = useState('');
  const [placing, setPlacing] = useState(false);
  const [placedOrder, setPlacedOrder] = useState(null);

  const placeOrder = async (event) => {
    event.preventDefault();
    setError('');

    if (!address.trim() || address.trim().length < 10) {
      setAddressError('Please enter a complete delivery address (at least 10 characters)');
      return;
    }
    setAddressError('');
    setPlacing(true);
    try {
      const order = await orderApi.placeOrder({
        restaurantId,
        restaurantName,
        deliveryAddress: address.trim(),
        paymentMethod,
        items,
      });
      setPlacedOrder(order);
      clearCart();
    } catch (err) {
      setError(err.message);
      if (err.fieldErrors) {
        setAddressError(err.fieldErrors.deliveryAddress || '');
      }
    } finally {
      setPlacing(false);
    }
  };

  if (placedOrder) {
    return (
      <div className="container section">
        <div className="confirmation-card">
          <span className="confirmation-emoji">🎉</span>
          <h1>Order placed successfully</h1>
          <p className="muted">
            Order <strong>{placedOrder.orderCode}</strong> is confirmed - your payment was processed
            successfully.
          </p>

          <div className="confirmation-grid">
            <div>
              <span className="muted">Status</span>
              <StatusBadge status={placedOrder.status} />
            </div>
            <div>
              <span className="muted">Payment id</span>
              <strong>{placedOrder.paymentId || 'not processed'}</strong>
            </div>
            <div>
              <span className="muted">Payment mode</span>
              <strong>{placedOrder.paymentMethod}</strong>
            </div>
            <div>
              <span className="muted">Total paid</span>
              <strong>{formatCurrency(placedOrder.totalAmount)}</strong>
            </div>
          </div>

          <ul className="confirmation-items">
            {placedOrder.items.map((item, index) => (
              <li key={`${placedOrder.id}-${index}`}>
                <span>
                  {item.quantity} × {item.name}
                </span>
                <span>{formatCurrency(item.lineTotal)}</span>
              </li>
            ))}
          </ul>

          <div className="confirmation-actions">
            <button type="button" className="btn btn-primary" onClick={() => navigate('/orders')}>
              Track my order
            </button>
            <Link className="btn btn-outline" to="/restaurants">
              Order something else
            </Link>
          </div>
        </div>

      </div>
    );
  }

  if (itemCount === 0) {
    return (
      <div className="container section">
        <div className="empty-state">
          <span className="empty-state-emoji">🛒</span>
          <h3>Your cart is empty</h3>
          <p>Add a few dishes from a restaurant and they will show up here.</p>
          <Link className="btn btn-primary" to="/restaurants">
            Browse restaurants
          </Link>
        </div>

      </div>
    );
  }

  return (
    <div className="container section">
      <div className="page-heading">
        <div>
          <h1>Checkout</h1>
          <p>
            {itemCount} item{itemCount > 1 ? 's' : ''} from {restaurantName}
          </p>
        </div>
        <button type="button" className="btn btn-ghost" onClick={clearCart}>
          Clear cart
        </button>
      </div>

      {error ? <Alert type="error">{error}</Alert> : null}

      <div className="checkout-layout">
        <div className="checkout-main">
          <section className="checkout-card">
            <h2>Order summary</h2>
            <ul className="cart-items">
              {items.map((item) => (
                <li key={item.id}>
                  <div className="cart-item-info">
                    <span className={item.vegetarian ? 'veg-dot veg' : 'veg-dot non-veg'} />
                    <div>
                      <strong>{item.name}</strong>
                      <span className="muted">{formatCurrency(item.price)} each</span>
                    </div>
                  </div>

                  <div className="quantity-control">
                    <button
                      type="button"
                      aria-label="decrease"
                      onClick={() => updateQuantity(item.id, item.quantity - 1)}
                    >
                      −
                    </button>
                    <span>{item.quantity}</span>
                    <button
                      type="button"
                      aria-label="increase"
                      onClick={() => updateQuantity(item.id, item.quantity + 1)}
                    >
                      +
                    </button>
                  </div>

                  <div className="cart-item-total">
                    <strong>{formatCurrency(item.price * item.quantity)}</strong>
                    <button type="button" className="link-danger" onClick={() => removeItem(item.id)}>
                      Remove
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          </section>

          <form className="checkout-card" onSubmit={placeOrder}>
            <h2>Delivery details</h2>

            <label className="field">
              <span>Delivery address</span>
              <textarea
                rows="3"
                value={address}
                onChange={(event) => {
                  setAddress(event.target.value);
                  setAddressError('');
                }}
                placeholder="House / flat number, street, area, city"
              />
              {addressError ? <small className="field-error">{addressError}</small> : null}
            </label>

            <fieldset className="payment-options">
              <legend>Payment method</legend>
              {PAYMENT_METHODS.map((method) => (
                <label
                  key={method.value}
                  className={`payment-option ${paymentMethod === method.value ? 'active' : ''}`}
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value={method.value}
                    checked={paymentMethod === method.value}
                    onChange={(event) => setPaymentMethod(event.target.value)}
                  />
                  <span>{method.label}</span>
                </label>
              ))}
            </fieldset>

            <p className="muted small">
              This is a demo application - no real money is charged.
            </p>

            <button type="submit" className="btn btn-primary btn-block" disabled={placing}>
              {placing ? 'Placing order...' : `Place order · ${formatCurrency(subtotal)}`}
            </button>
          </form>
        </div>

        <aside className="cart-summary-card">
          <h3>Bill details</h3>
          <div className="summary-row">
            <span>Item total</span>
            <strong>{formatCurrency(subtotal)}</strong>
          </div>
          <div className="summary-row">
            <span>Delivery fee</span>
            <strong>Free</strong>
          </div>
          <div className="summary-row">
            <span>Taxes</span>
            <strong>Included</strong>
          </div>
          <div className="summary-row total">
            <span>To pay</span>
            <strong>{formatCurrency(subtotal)}</strong>
          </div>
        </aside>
      </div>

    </div>
  );
}
