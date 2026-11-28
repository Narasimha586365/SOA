import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { orderApi, paymentApi } from '../api/orderApi';
import { useAuth } from '../context/AuthContext';
import { Alert, EmptyState, Loader, StatusBadge } from '../components/ui';
import { formatCurrency, formatDate } from '../utils/format';

/**
 * Orders page - shows the order history of the logged-in customer and lets them retry a
 * payment that is still PAYMENT_PENDING. Order data comes from ORDER-SERVICE and the payment
 * reference from PAYMENT-SERVICE, both through the API Gateway.
 */
export default function Orders() {
  const { user } = useAuth();
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busyOrder, setBusyOrder] = useState(null);
  const [paymentInfo, setPaymentInfo] = useState(null);

  const loadOrders = useCallback(async () => {
    if (!user?.userId) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    try {
      const data = await orderApi.byUser(user.userId);
      setOrders(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [user?.userId]);

  useEffect(() => {
    loadOrders();
  }, [loadOrders]);

  const retryPayment = async (order) => {
    setBusyOrder(order.id);
    setError('');
    try {
      const updated = await orderApi.pay(order.id);
      setOrders((current) => current.map((entry) => (entry.id === updated.id ? updated : entry)));
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyOrder(null);
    }
  };

  const showPayment = async (order) => {
    try {
      const payment = await paymentApi.getById(order.paymentId);
      setPaymentInfo(payment);
    } catch (err) {
      setError(err.message);
    }
  };

  if (loading) {
    return (
      <div className="container section">
        <Loader label="Loading your orders..." />
      </div>
    );
  }

  return (
    <div className="container section">
      <div className="page-heading">
        <div>
          <h1>My orders</h1>
          <p>Live status of every order you placed on DemandBite.</p>
        </div>
        <button type="button" className="btn btn-outline" onClick={loadOrders}>
          Refresh
        </button>
      </div>

      {error ? <Alert type="error">{error}</Alert> : null}

      {paymentInfo ? (
        <Alert type="info">
          Payment {paymentInfo.paymentId} for order {paymentInfo.orderId}: {paymentInfo.status} ·{' '}
          {formatCurrency(paymentInfo.amount)} · ref {paymentInfo.transactionRef}{' '}
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setPaymentInfo(null)}>
            close
          </button>
        </Alert>
      ) : null}

      {orders.length === 0 ? (
        <EmptyState
          emoji="🧾"
          title="No orders yet"
          message="Browse a restaurant, add dishes to your cart and place your first DemandBite order."
          action={
            <Link className="btn btn-primary" to="/restaurants">
              Browse restaurants
            </Link>
          }
        />
      ) : null}

      <div className="order-list">
        {orders.map((order) => (
          <article key={order.id} className="order-card">
            <header className="order-card-header">
              <div>
                <h3>{order.restaurantName}</h3>
                <p className="muted">
                  {order.orderCode} · {formatDate(order.createdAt)}
                </p>
              </div>
              <StatusBadge status={order.status} />
            </header>

            <ul className="order-items">
              {order.items.map((item) => (
                <li key={`${order.id}-${item.menuItemId}-${item.name}`}>
                  <span>
                    {item.quantity} × {item.name}
                  </span>
                  <span>{formatCurrency(item.lineTotal)}</span>
                </li>
              ))}
            </ul>

            <footer className="order-card-footer">
              <div className="order-meta">
                <span>
                  Payment: <strong>{order.paymentMethod}</strong>
                  {order.paymentId ? ` · ${order.paymentId}` : ''}
                </span>
                <span className="muted">Deliver to: {order.deliveryAddress}</span>
              </div>

              <div className="order-actions">
                <strong className="order-total">{formatCurrency(order.totalAmount)}</strong>
                {order.paymentId ? (
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => showPayment(order)}>
                    Payment details
                  </button>
                ) : null}
                {order.status === 'PAYMENT_PENDING' || order.status === 'PENDING' ? (
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    disabled={busyOrder === order.id}
                    onClick={() => retryPayment(order)}
                  >
                    {busyOrder === order.id ? 'Processing...' : 'Pay now'}
                  </button>
                ) : null}
              </div>
            </footer>
          </article>
        ))}
      </div>
    </div>
  );
}
