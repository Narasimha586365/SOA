import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Alert } from '../components/ui';
import { validateLoginForm } from '../utils/format';

/**
 * Login page. The form posts to POST /api/auth/login through the API Gateway; the JWT that
 * comes back is stored by AuthContext and attached to every later request.
 */
export default function Login() {
  const { login, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [form, setForm] = useState({ email: '', password: '' });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [info, setInfo] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const redirectTo = location.state?.from || '/';
  const justRegistered = location.state?.registered;

  useEffect(() => {
    if (isAuthenticated) {
      navigate(redirectTo, { replace: true });
    }
  }, [isAuthenticated, navigate, redirectTo]);

  useEffect(() => {
    if (justRegistered) {
      setInfo('Registration successful. Please login.');
      setForm((current) => ({ ...current, email: justRegistered }));
    } else if (location.state?.reason === 'login-required') {
      setInfo('Please login to continue.');
    }
  }, [justRegistered, location.state]);

  const update = (field) => (event) => {
    setForm((current) => ({ ...current, [field]: event.target.value }));
    setErrors((current) => ({ ...current, [field]: undefined }));
    setServerError('');
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    const validationErrors = validateLoginForm(form);
    setErrors(validationErrors);
    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    setSubmitting(true);
    setServerError('');
    try {
      await login({ email: form.email.trim(), password: form.password });
      navigate(redirectTo, { replace: true });
    } catch (error) {
      setServerError(error.message || 'Login failed');
    } finally {
      setSubmitting(false);
    }
  };

  const useDemoAccount = () => {
    setForm({ email: 'demo@demandbite.com', password: 'Demo@123' });
    setErrors({});
    setServerError('');
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <h1>Welcome back</h1>
        <p className="auth-subtitle">Login to browse restaurants and place your order.</p>

        {info ? <Alert type="info">{info}</Alert> : null}
        <Alert type="error">{serverError}</Alert>

        <form onSubmit={handleSubmit} noValidate>
          <label className="field">
            <span>Email</span>
            <input
              type="email"
              value={form.email}
              onChange={update('email')}
              placeholder="student@gmail.com"
              autoComplete="username"
            />
            {errors.email ? <small className="field-error">{errors.email}</small> : null}
          </label>

          <label className="field">
            <span>Password</span>
            <input
              type="password"
              value={form.password}
              onChange={update('password')}
              placeholder="Your password"
              autoComplete="current-password"
            />
            {errors.password ? <small className="field-error">{errors.password}</small> : null}
          </label>

          <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
            {submitting ? 'Logging in...' : 'Login'}
          </button>
        </form>

        <button type="button" className="btn btn-ghost btn-block" onClick={useDemoAccount}>
          Use demo account (demo@demandbite.com)
        </button>

        <p className="auth-footer">
          New to DemandBite? <Link to="/register">Create an account</Link>
        </p>
      </div>
    </div>
  );
}
