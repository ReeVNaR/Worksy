import { useEffect, useState } from 'react';
import { Bell, Check, RefreshCw } from 'lucide-react';
import { messagingNotifApi } from '../api/messagingNotifApi';
import { formatDateTime } from '../utils/formatters';

export default function NotificationsBell() {
  const [open, setOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [items, setItems] = useState([]);
  const [pageInfo, setPageInfo] = useState({ page: 0, totalPages: 0, first: true, last: true });

  async function loadNotifications(targetPage = pageInfo.page) {
    try {
      const [countData, listData] = await Promise.all([
        messagingNotifApi.getUnreadNotificationCount(),
        messagingNotifApi.getNotifications({ page: targetPage, size: 6 }),
      ]);
      setUnreadCount(countData?.unreadCount || 0);
      setItems(listData?.content || []);
      setPageInfo({
        page: listData?.page ?? 0,
        totalPages: listData?.totalPages ?? 0,
        first: listData?.first ?? true,
        last: listData?.last ?? true,
      });
    } catch {
      // Ignore transient poll errors
    }
  }

  useEffect(() => {
    loadNotifications(0);
  }, []);

  async function markRead(id) {
    await messagingNotifApi.markNotificationRead(id);
    await loadNotifications(pageInfo.page);
  }

  return (
    <div style={{ position: 'relative' }}>
      <button
        type="button"
        className="btn btn-secondary"
        onClick={() => {
          const next = !open;
          setOpen(next);
          if (next) loadNotifications(0);
        }}
        aria-label="Notifications"
      >
        <Bell size={16} />
        {unreadCount > 0 && <span className="badge badge-primary">{unreadCount}</span>}
      </button>

      {open && (
        <div className="notif-popover stack">
          <div className="space-between">
            <strong style={{ fontSize: '0.92rem' }}>Notifications ({unreadCount} unread)</strong>
            <div className="row" style={{ gap: '4px' }}>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                title="Refresh notifications"
                onClick={() => loadNotifications(pageInfo.page)}
              >
                <RefreshCw size={14} />
              </button>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setOpen(false)}>
                Close
              </button>
            </div>
          </div>

          {items.length === 0 ? (
            <p className="muted" style={{ margin: '6px 0' }}>No notifications yet.</p>
          ) : (
            <div className="stack" style={{ gap: '8px' }}>
              {items.map((n) => (
                <div
                  key={n.id}
                  style={{
                    padding: '8px 10px',
                    borderRadius: '8px',
                    border: '1px solid var(--border)',
                    background: n.read ? '#fff' : '#f8faff',
                  }}
                >
                  <div className="space-between" style={{ gap: '6px' }}>
                    <strong style={{ fontSize: '0.84rem' }}>{n.title}</strong>
                    {!n.read && (
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        title="Mark read"
                        onClick={() => markRead(n.id)}
                      >
                        <Check size={14} />
                      </button>
                    )}
                  </div>
                  <div className="muted" style={{ fontSize: '0.8rem' }}>{n.message}</div>
                  <div className="muted" style={{ fontSize: '0.72rem', marginTop: '4px' }}>
                    {n.type} · {formatDateTime(n.createdAt)}
                  </div>
                </div>
              ))}
            </div>
          )}

          {pageInfo.totalPages > 1 && (
            <div className="space-between" style={{ paddingTop: '4px', borderTop: '1px solid var(--border)' }}>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                disabled={pageInfo.first}
                onClick={() => loadNotifications(pageInfo.page - 1)}
              >
                Prev
              </button>
              <span className="muted" style={{ fontSize: '0.78rem' }}>
                Page {pageInfo.page + 1} / {pageInfo.totalPages}
              </span>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                disabled={pageInfo.last}
                onClick={() => loadNotifications(pageInfo.page + 1)}
              >
                Next
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
