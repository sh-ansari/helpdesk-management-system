import apiClient from './client';

export const userApi = {
  list: async (params) => {
    const cleaned = Object.fromEntries(
      Object.entries(params || {}).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const { data } = await apiClient.get('/users', { params: cleaned });
    return data;
  },
  listActiveAgents: async () => {
    const { data } = await apiClient.get('/users/agents');
    return data;
  },
  create: async (payload) => {
    const { data } = await apiClient.post('/users', payload);
    return data;
  },
  update: async (id, payload) => {
    const { data } = await apiClient.put(`/users/${id}`, payload);
    return data;
  },
  updateStatus: async (id, active) => {
    const { data } = await apiClient.patch(`/users/${id}/status`, { active });
    return data;
  },
};
