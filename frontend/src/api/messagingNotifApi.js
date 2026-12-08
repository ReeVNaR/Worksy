import { api } from './client';

export const messagingNotifApi = {
  getChannels: (params) => api.get('/api/v1/channels', params),
  getChannel: (id) => api.get(`/api/v1/channels/${id}`),
  createChannel: (body) => api.post('/api/v1/channels', body),
  archiveChannel: (id) => api.patch(`/api/v1/channels/${id}/archive`),
  getChannelMessages: (channelId, params) => api.get(`/api/v1/channels/${channelId}/messages`, params),
  sendChannelMessage: (channelId, body) => api.post(`/api/v1/channels/${channelId}/messages`, body),

  sendDirectMessage: (body) => api.post('/api/v1/messages/direct', body),
  getDirectThread: (employeeId, params) => api.get(`/api/v1/messages/direct/${employeeId}`, params),
  getDirectUnreadCount: () => api.get('/api/v1/messages/direct/unread-count'),
  markMessageRead: (id) => api.patch(`/api/v1/messages/${id}/read`),
  editMessage: (id, content) => api.put(`/api/v1/messages/${id}`, { content }),
  deleteMessage: (id) => api.del(`/api/v1/messages/${id}`),

  getNotifications: (params) => api.get('/api/v1/notifications/me', params),
  getUnreadNotificationCount: () => api.get('/api/v1/notifications/me/unread-count'),
  markNotificationRead: (id) => api.patch(`/api/v1/notifications/${id}/read`),
};
