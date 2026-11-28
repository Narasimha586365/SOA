import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';

/**
 * Top navigation: brand, main links, cart badge and the login / profile area.
 */
export default function Navbar() {
  const { isAuthenticated, user, logout } = useAuth();
  const { itemCount } = useCart();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);

  const closeMenu = () => setOpen(false);

  const handleLogout = () => {
    logout();
    closeMenu();
    navigate('/');
  };

  return (
    <header className="navbar">
      <div className="container navbar-inner">
        <Link className="brand" to="/" onClick={closeMenu}>
          <span className="brand-mark">DB</span>
          <span className="brand-text">
            Demand<strong>Bite</strong>
          </span>
        </Link>

        <button
          type="button"
          className="navbar-toggle"
          aria-label="Toggle navigation"
          onClick={() => setOpen((value) => !value)}
        >
          ☰
        </button>

        <nav className={`navbar-links ${open ? 'open' : ''}`}>
          <NavLink to="/" onClick={closeMenu} end>
            Home
          </NavLink>
          <NavLink to="/restaurants" onClick={closeMenu}>
            Restaurants
          </NavLink>
          <NavLink to="/orders" onClick={closeMenu}>
            Orders
          </NavLink>
          <NavLink to="/profile" onClick={closeMenu}>
            Profile
          </NavLink>

          <Link className="cart-link" to="/cart" onClick={closeMenu}>
            Cart
            {itemCount > 0 ? <span className="cart-badge">{itemCount}</span> : null}
          </Link>

          {isAuthenticated ? (
            <div className="navbar-user">
              <span className="user-chip" title={user?.email}>
                {user?.name || user?.email}
              </span>
              <button type="button" className="btn btn-ghost btn-sm" onClick={handleLogout}>
                Logout
              </button>
            </div>
          ) : (
            <div className="navbar-auth">
              <NavLink className="btn btn-ghost btn-sm" to="/login" onClick={closeMenu}>
                Login
              </NavLink>
              <NavLink className="btn btn-primary btn-sm" to="/register" onClick={closeMenu}>
                Sign up
              </NavLink>
            </div>
          )}
        </nav>
      </div>
    </header>
  );
}
