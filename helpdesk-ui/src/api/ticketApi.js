import apiClient from './client';

export const ticketApi = {
  list: async (params) => {
    const cleaned = Object.fromEntries(
      Object.entries(params || {}).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const { data } = await apiClient.get('/tickets', { params: cleaned });
    return data;
  },
  getById: async (id) => {
    const { data } = await apiClient.get(`/tickets/${id}`);
    return data;
  },
  create: async (payload) => {
    const { data } = await apiClient.post('/tickets', payload);
    return data;
  },
  update: async (id, payload) => {
    const { data } = await apiClient.put(`/tickets/${id}`, payload);
    return data;
  },
  assign: async (id, assigneeId) => {
    const { data } = await apiClient.patch(`/tickets/${id}/assign`, { assigneeId });
    return data;
  },
  updateStatus: async (id, payload) => {
    const { data } = await apiClient.patch(`/tickets/${id}/status`, payload);
    return data;
  },
};
