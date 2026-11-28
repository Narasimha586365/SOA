import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';

/**
 * Profile page - normal customer account information. The JWT issued by AUTH-SERVICE stays inside
 * AuthContext / localStorage and is never rendered anywhere in the UI.
 */
export default function Profile() {
  const { user, logout } = useAuth();
  const { itemCount, clearCart } = useCart();

  return (
    <div className="container section">
      <div className="page-heading">
        <div>
          <h1>My profile</h1>
          <p>Your DemandBite account details.</p>
        </div>
        <button
          type="button"
          className="btn btn-outline"
          onClick={() => {
            clearCart();
            logout();
          }}
        >
          Logout
        </button>
      </div>

      <div className="profile-grid">
        <section className="checkout-card">
          <h2>Account</h2>
          <dl className="detail-list">
            <div>
              <dt>Name</dt>
              <dd>{user?.name || '-'}</dd>
            </div>
            <div>
              <dt>Email</dt>
              <dd>{user?.email || '-'}</dd>
            </div>
            <div>
              <dt>User id</dt>
              <dd>{user?.userId ?? '-'}</dd>
            </div>
            <div>
              <dt>Role</dt>
              <dd>{user?.role || 'USER'}</dd>
            </div>
            <div>
              <dt>Items in cart</dt>
              <dd>{itemCount}</dd>
            </div>
          </dl>
        </section>
      </div>
    </div>
  );
}
