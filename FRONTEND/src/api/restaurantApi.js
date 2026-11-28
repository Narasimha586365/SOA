import httpClient from './httpClient';

/**
 * Restaurant service endpoints (JWT required for all of them).
 */
export const restaurantApi = {
  list: async ({ search = '', cuisine = '' } = {}) => {
    const { data } = await httpClient.get('/api/restaurants', {
      params: { search: search || undefined, cuisine: cuisine || undefined },
    });
    return data;
  },

  getById: async (id) => {
    const { data } = await httpClient.get(`/api/restaurants/${id}`);
    return data;
  },

  getMenu: async (id) => {
    const { data } = await httpClient.get(`/api/restaurants/${id}/menu`);
    return data;
  },

  addMenuItem: async (restaurantId, item) => {
    const { data } = await httpClient.post(`/api/restaurants/${restaurantId}/menu`, item);
    return data;
  },

  updateMenuItem: async (restaurantId, itemId, item) => {
    const { data } = await httpClient.put(`/api/restaurants/${restaurantId}/menu/${itemId}`, item);
    return data;
  },

  deleteMenuItem: async (restaurantId, itemId) => {
    await httpClient.delete(`/api/restaurants/${restaurantId}/menu/${itemId}`);
    return true;
  },
};
