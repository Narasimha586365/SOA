/**
 * Small formatting and validation helpers shared by the pages.
 */

/** 320 -> "₹320" (kept as a plain string so it also renders in environments without the rupee font). */
export function formatCurrency(amount) {
  const value = Number(amount ?? 0);
  return `₹${value.toFixed(value % 1 === 0 ? 0 : 2)}`;
}

export function formatDate(value) {
  if (!value) return '-';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '-';
  return date.toLocaleString('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

/** Email validation used by the register / login forms (matches the backend rule). */
export const EMAIL_PATTERN = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

export function validateRegisterForm({ name, email, password, confirmPassword }) {
  const errors = {};
  if (!name || !name.trim()) {
    errors.name = 'Name is required';
  } else if (name.trim().length < 2) {
    errors.name = 'Name must be at least 2 characters';
  }

  if (!email || !email.trim()) {
    errors.email = 'Email is required';
  } else if (!EMAIL_PATTERN.test(email.trim())) {
    errors.email = 'Enter a valid email address (example: student@gmail.com)';
  }

  if (!password) {
    errors.password = 'Password is required';
  } else if (password.length < 8) {
    errors.password = 'Password must be at least 8 characters';
  }

  if (!confirmPassword) {
    errors.confirmPassword = 'Please confirm your password';
  } else if (password !== confirmPassword) {
    errors.confirmPassword = 'Passwords do not match';
  }

  return errors;
}

export function validateLoginForm({ email, password }) {
  const errors = {};
  if (!email || !email.trim()) {
    errors.email = 'Email is required';
  } else if (!EMAIL_PATTERN.test(email.trim())) {
    errors.email = 'Enter a valid email address';
  }
  if (!password) {
    errors.password = 'Password is required';
  }
  return errors;
}

/** Order status -> CSS class used for the status badge. */
export function statusClass(status) {
  switch ((status || '').toUpperCase()) {
    case 'CONFIRMED':
    case 'PAID':
      return 'badge badge-success';
    case 'ACCEPTED':
      return 'badge badge-info';
    case 'PENDING':
    case 'PAYMENT_PENDING':
      return 'badge badge-warning';
    case 'REJECTED':
      return 'badge badge-danger';
    default:
      return 'badge';
  }
}

/** Decodes the payload of a JWT (used on the profile page to show the claims). */
export function decodeJwtPayload(token) {
  if (!token) return null;
  try {
    const payload = token.split('.')[1];
    const normalised = payload.replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(normalised)
        .split('')
        .map((char) => `%${`00${char.charCodeAt(0).toString(16)}`.slice(-2)}`)
        .join(''),
    );
    return JSON.parse(json);
  } catch {
    return null;
  }
}
