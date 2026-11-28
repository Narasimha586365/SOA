import httpClient from './httpClient';

/**
 * Auth service endpoints - POST /api/auth/register and POST /api/auth/login are public,
 * GET /api/auth/me requires the JWT.
 */
export const authApi = {
  register: async ({ name, email, password }) => {
    const { data } = await httpClient.post('/api/auth/register', { name, email, password });
    return data;
  },

  login: async ({ email, password }) => {
    const { data } = await httpClient.post('/api/auth/login', { email, password });
    return data; // { token, tokenType, username, userId, name, email, role, issuedAt, expiresAt }
  },

  me: async () => {
    const { data } = await httpClient.get('/api/auth/me');
    return data;
  },

  health: async () => {
    const { data } = await httpClient.get('/api/auth/health');
    return data;
  },
};
