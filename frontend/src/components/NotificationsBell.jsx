import { useEffect, useState } from 'react';
import { Bell, Check } from 'lucide-react';
import { apiRequest } from '../api/client';

export default function NotificationsBell() {
  const [open, setOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [items, setItems] = useState([]);

  async function loadNotifications() {
    try {
      const [countData, listData] = await Promise.all([
        apiRequest('/api/v1/notifications/me/unread-count'),
        apiRequest('/api/v1/notifications/me?size=8'),
      ]);
      setUnreadCount(countData?.unreadCount || 0);
      setItems(listData?.content || []);
    } catch {
      // Ignore transient poll errors
    }
  }

  useEffect(() => {
    loadNotifications();
  }, []);

  async function markRead(id) {
    await apiRequest(`/api/v1/notifications/${id}/read`, { method: 'PATCH' });
    await loadNotifications();
  }

  return (
    <div style={{ position: 'relative' }}>
      <button
        type="button"
        className="btn btn-secondary"
        onClick={() => {
          const next = !open;
          setOpen(next);
          if (next) loadNotifications();
        }}
        aria-label="Notifications"
      >
        <Bell size={16} />
        {unreadCount > 0 && <span className="badge badge-primary">{unreadCount}</span>}
      </button>

      {open && (
        <div className="notif-popover stack">
          <div className="space-between">
            <strong style={{ fontSize: '0.92rem' }}>Notifications</strong>
            <button type="button" className="btn btn-ghost" onClick={() => setOpen(false)}>
              Close
            </button>
          </div>
          {items.length === 0 ? (
            <p className="muted" style={{ margin: '6px 0' }}>No notifications yet.</p>
          ) : (
            items.map((n) => (
              <div
                key={n.id}
                style={{
                  padding: '8px 10px',
                  borderRadius: '8px',
                  border: '1px solid var(--border)',
                  background: n.read ? '#fff' : '#f8faff',
                }}
              >
                <div className="space-between">
                  <strong style={{ fontSize: '0.84rem' }}>{n.title}</strong>
                  {!n.read && (
                    <button
                      type="button"
                      className="btn btn-ghost"
                      title="Mark read"
                      onClick={() => markRead(n.id)}
                    >
                      <Check size={14} />
                    </button>
                  )}
                </div>
                <div className="muted" style={{ fontSize: '0.8rem' }}>{n.message}</div>
              </div>
            ))
          )}
        </div>
      )}
    </div>
  );
}
