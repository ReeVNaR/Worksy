import { api } from './client';

export const ticketingHrApi = {
  createTicket: (body) => api.post('/api/v1/tickets', body),
  getMyTickets: (params) => api.get('/api/v1/tickets/me', params),
  getTicketsQueue: (params) => api.get('/api/v1/tickets', params),
  getTicket: (id) => api.get(`/api/v1/tickets/${id}`),
  assignTicket: (id, assigneeId) => api.patch(`/api/v1/tickets/${id}/assign`, { assigneeId }),
  updateTicketPriority: (id, priority) => api.patch(`/api/v1/tickets/${id}/priority`, { priority }),
  updateTicketStatus: (id, status) => api.patch(`/api/v1/tickets/${id}/status`, { status }),
  getTicketComments: (id, params) => api.get(`/api/v1/tickets/${id}/comments`, params),
  addTicketComment: (id, body) => api.post(`/api/v1/tickets/${id}/comments`, body),

  createHrRequest: (body) => api.post('/api/v1/hr-requests', body),
  getMyHrRequests: (params) => api.get('/api/v1/hr-requests/me', params),
  getHrRequestsQueue: (params) => api.get('/api/v1/hr-requests', params),
  getHrRequest: (id) => api.get(`/api/v1/hr-requests/${id}`),
  reviewHrRequest: (id, body) => api.patch(`/api/v1/hr-requests/${id}/review`, body),
  cancelHrRequest: (id) => api.patch(`/api/v1/hr-requests/${id}/cancel`),
};
