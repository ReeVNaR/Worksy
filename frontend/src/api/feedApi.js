import { api } from './client';

export const feedApi = {
  getPosts: (params) => api.get('/api/v1/posts', params),
  getAnnouncements: (params) => api.get('/api/v1/posts/announcements', params),
  getMyPosts: (params) => api.get('/api/v1/posts/me', params),
  getPostsByEmployee: (employeeId, params) => api.get(`/api/v1/posts/employee/${employeeId}`, params),
  getPost: (id) => api.get(`/api/v1/posts/${id}`),
  createPost: (body) => api.post('/api/v1/posts', body),
  updatePost: (id, body) => api.put(`/api/v1/posts/${id}`, body),
  deletePost: (id) => api.del(`/api/v1/posts/${id}`),

  getReactions: (postId) => api.get(`/api/v1/posts/${postId}/reactions`),
  addReaction: (postId, reactionType) => api.post(`/api/v1/posts/${postId}/reactions`, { reactionType }),
  upsertReaction: (postId, reactionType) => api.put(`/api/v1/posts/${postId}/reactions`, { reactionType }),
  removeReaction: (postId) => api.del(`/api/v1/posts/${postId}/reactions`),

  getComments: (postId, params) => api.get(`/api/v1/posts/${postId}/comments`, params),
  addComment: (postId, body) => api.post(`/api/v1/posts/${postId}/comments`, body),
  updateComment: (postId, commentId, content) =>
    api.put(`/api/v1/posts/${postId}/comments/${commentId}`, { content }),
  deleteComment: (postId, commentId) => api.del(`/api/v1/posts/${postId}/comments/${commentId}`),
};
