import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { authApi } from '../api/authApi';
import { TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from '../api/httpClient';
import { decodeJwtPayload } from '../utils/format';

/**
 * Authentication state for the whole app.
 *
 * The JWT always comes from AUTH-SERVICE through the API Gateway - nothing is faked in the
 * frontend. The token is stored in localStorage (acceptable for this development/demo project)
 * and is attached to every API call by the Axios interceptor in api/httpClient.js.
 */
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_STORAGE_KEY));
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem(USER_STORAGE_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw);
    } catch {
      return null;
    }
  });

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
    setToken(null);
    setUser(null);
  }, []);

  /** Calls POST /api/auth/login and keeps the returned JWT. */
  const login = useCallback(async (credentials) => {
    const response = await authApi.login(credentials);
    const profile = {
      userId: response.userId,
      name: response.name,
      email: response.email || response.username,
      role: response.role,
      expiresAt: response.expiresAt,
    };
    localStorage.setItem(TOKEN_STORAGE_KEY, response.token);
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(profile));
    setToken(response.token);
    setUser(profile);
    return response;
  }, []);

  /** Calls POST /api/auth/register - the user then logs in with the new credentials. */
  const register = useCallback(async (payload) => authApi.register(payload), []);

  /** Reacts to an expired / rejected token reported by the Axios interceptor. */
  useEffect(() => {
    const handleUnauthorized = () => {
      setToken(null);
      setUser(null);
    };
    window.addEventListener('demandbite:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('demandbite:unauthorized', handleUnauthorized);
  }, []);

  const claims = useMemo(() => decodeJwtPayload(token), [token]);

  const value = useMemo(
    () => ({
      token,
      user,
      claims,
      isAuthenticated: Boolean(token),
      login,
      register,
      logout,
    }),
    [token, user, claims, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth() must be used inside an <AuthProvider>');
  }
  return context;
}
