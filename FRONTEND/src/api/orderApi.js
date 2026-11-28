import httpClient from './httpClient';

/**
 * Order service endpoints. Placing an order also triggers the payment call inside the backend
 * (ORDER-SERVICE -> PAYMENT-SERVICE through Eureka).
 */
export const orderApi = {
  placeOrder: async ({ restaurantId, restaurantName, deliveryAddress, paymentMethod, items }) => {
    const { data } = await httpClient.post('/api/orders', {
      restaurantId,
      restaurantName,
      deliveryAddress,
      paymentMethod,
      items: items.map((item) => ({
        menuItemId: item.id,
        name: item.name,
        price: item.price,
        quantity: item.quantity,
      })),
    });
    return data;
  },

  getById: async (id) => {
    const { data } = await httpClient.get(`/api/orders/${id}`);
    return data;
  },

  byUser: async (userId) => {
    const { data } = await httpClient.get(`/api/orders/user/${userId}`);
    return data;
  },

  all: async () => {
    const { data } = await httpClient.get('/api/orders');
    return data;
  },

  updateStatus: async (id, status) => {
    const { data } = await httpClient.put(`/api/orders/${id}/status`, { status });
    return data;
  },

  pay: async (id) => {
    const { data } = await httpClient.post(`/api/orders/${id}/pay`);
    return data;
  },
};

export const paymentApi = {
  getById: async (paymentId) => {
    const { data } = await httpClient.get(`/api/payments/${paymentId}`);
    return data;
  },

  byOrder: async (orderCode) => {
    const { data } = await httpClient.get(`/api/payments/order/${orderCode}`);
    return data;
  },
};
