import apiClient from './client';

export const commentApi = {
  list: async (ticketId) => {
    const { data } = await apiClient.get(`/tickets/${ticketId}/comments`);
    return data;
  },
  create: async (ticketId, payload) => {
    const { data } = await apiClient.post(`/tickets/${ticketId}/comments`, payload);
    return data;
  },
};
