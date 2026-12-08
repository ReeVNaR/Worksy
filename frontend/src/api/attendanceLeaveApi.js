import { api } from './client';

export const attendanceLeaveApi = {
  clockIn: (body) => api.post('/api/v1/attendance/clock-in', body),
  clockOut: (body) => api.post('/api/v1/attendance/clock-out', body || {}),
  getMyAttendance: (params) => api.get('/api/v1/attendance/me', params),
  getTeamAttendance: (params) => api.get('/api/v1/attendance/team', params),

  getLeaveBalances: (params) => api.get('/api/v1/leaves/balances/me', params),
  applyLeave: (body) => api.post('/api/v1/leaves', body),
  getMyLeaves: (params) => api.get('/api/v1/leaves/me', params),
  getPendingApprovals: (params) => api.get('/api/v1/leaves/pending-approvals', params),
  reviewLeave: (id, body) => api.patch(`/api/v1/leaves/${id}/review`, body),
  cancelLeave: (id) => api.patch(`/api/v1/leaves/${id}/cancel`),
};
