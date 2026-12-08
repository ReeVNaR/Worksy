import { useState } from 'react';
import { Activity, KeyRound, RefreshCw, User } from 'lucide-react';
import { authApi } from '../api/authApi';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, statusBadgeClass } from '../utils/formatters';

export default function ProfilePage() {
  const { user, health, refreshProfile, refreshHealth } = useAuth();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function handleChangePassword(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await authApi.changePassword({ currentPassword, newPassword });
      setCurrentPassword('');
      setNewPassword('');
      setNotice('Your password has been updated.');
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="grid-2">
      <section className="card stack">
        <div className="space-between">
          <div className="row">
            <User size={18} />
            <h3 style={{ margin: 0 }}>My Employee Profile</h3>
          </div>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => refreshProfile()}
          >
            <RefreshCw size={14} /> Refresh
          </button>
        </div>

        <div className="row" style={{ flexWrap: 'wrap' }}>
          <span className="badge">{user?.employeeCode}</span>
          <span className={`badge ${statusBadgeClass(user?.status)}`}>{user?.status}</span>
          <span className="badge badge-primary">{user?.role?.name}</span>
        </div>

        <div className="stack" style={{ gap: '8px', fontSize: '0.92rem' }}>
          <div><strong>Name:</strong> {user?.firstName} {user?.lastName}</div>
          <div><strong>Email:</strong> {user?.email}</div>
          <div><strong>Job Title:</strong> {user?.jobTitle}</div>
          <div><strong>Phone:</strong> {user?.phone || '—'}</div>
          <div><strong>Department:</strong> {user?.department?.name} ({user?.department?.code})</div>
          <div><strong>Manager:</strong> {user?.manager?.fullName || 'None'}</div>
          <div><strong>Hire Date:</strong> {user?.hireDate}</div>
          <div><strong>Last Updated:</strong> {formatDateTime(user?.updatedAt)}</div>
        </div>

        <div className="subcard space-between">
          <div className="row">
            <Activity size={16} />
            <span>Backend Service ({health?.service || 'worksy'})</span>
          </div>
          <div className="row">
            <span className={`badge ${statusBadgeClass(health?.status)}`}>{health?.status || 'UNKNOWN'}</span>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => refreshHealth()}>
              Check
            </button>
          </div>
        </div>
      </section>

      <section className="card stack">
        <div className="row">
          <KeyRound size={18} />
          <h3 style={{ margin: 0 }}>Change Password</h3>
        </div>

        {error && <div className="alert-error">{error}</div>}
        {notice && <div className="alert-success">{notice}</div>}

        <form onSubmit={handleChangePassword} className="stack">
          <div>
            <label className="muted" htmlFor="curr-pw">Current Password</label>
            <input
              id="curr-pw"
              type="password"
              className="input"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              required
            />
          </div>
          <div>
            <label className="muted" htmlFor="new-pw">New Password</label>
            <input
              id="new-pw"
              type="password"
              className="input"
              placeholder="Min 8 chars, upper, lower, digit, special"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              required
            />
          </div>
          <button type="submit" className="btn btn-primary">Update Password</button>
        </form>
      </section>
    </div>
  );
}
