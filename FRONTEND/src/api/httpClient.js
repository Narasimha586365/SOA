import axios from 'axios';

/**
 * Single Axios instance used by the whole DemandBite frontend.
 *
 * Every request goes to the API GATEWAY (default http://localhost:8080) - the React app never
 * calls the microservices directly. On logout / 401 the stored JWT is removed and the user is
 * sent back to the login page.
 */

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

export const TOKEN_STORAGE_KEY = 'demandbite.token';
export const USER_STORAGE_KEY = 'demandbite.user';

const httpClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 20000,
  headers: { 'Content-Type': 'application/json' },
});

/** Adds "Authorization: Bearer <JWT>" to every protected request. */
httpClient.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_STORAGE_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

/**
 * Normalises errors and handles an expired / invalid token globally.
 */
httpClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const requestUrl = error.config?.url || '';

    if (status === 401 && !requestUrl.includes('/api/auth/login')) {
      // Token expired or missing -> clear the session so the UI can react.
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(USER_STORAGE_KEY);
      window.dispatchEvent(new Event('demandbite:unauthorized'));
    }

    return Promise.reject({
      status,
      message: extractErrorMessage(error),
      fieldErrors: error.response?.data?.fieldErrors || null,
      isNetworkError: !error.response,
    });
  },
);

function extractErrorMessage(error) {
  if (!error.response) {
    return 'Cannot reach DemandBite right now. Please check your connection and try again.';
  }
  const data = error.response.data;
  if (data && typeof data === 'object' && data.message) {
    return data.message;
  }
  if (error.response.status === 401) {
    return 'Your session has expired. Please login again.';
  }
  if (error.response.status === 403) {
    return 'You are not allowed to perform this action.';
  }
  return 'Something went wrong. Please try again.';
}

export default httpClient;
