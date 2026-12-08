import { api } from './client';

export const authApi = {
  getHealth: () => api.get('/api/v1/health'),
  login: (credentials) => api.post('/api/v1/auth/login', credentials),
  getMe: () => api.get('/api/v1/auth/me'),
  logout: () => api.post('/api/v1/auth/logout'),
  changePassword: (body) => api.post('/api/v1/auth/change-password', body),
  adminResetPassword: (employeeId, password) =>
    api.put(`/api/v1/auth/employees/${employeeId}/password`, { password }),
};
