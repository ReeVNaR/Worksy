import { api } from './client';

export const orgApi = {
  getEmployees: (params) => api.get('/api/v1/employees', params),
  getEmployee: (id) => api.get(`/api/v1/employees/${id}`),
  createEmployee: (body) => api.post('/api/v1/employees', body),
  updateEmployee: (id, body) => api.put(`/api/v1/employees/${id}`, body),
  updateEmployeeStatus: (id, status) => api.patch(`/api/v1/employees/${id}/status`, { status }),
  getDepartments: (params) => api.get('/api/v1/departments', params),
  getDepartment: (id) => api.get(`/api/v1/departments/${id}`),
  getRoles: () => api.get('/api/v1/roles'),
};
