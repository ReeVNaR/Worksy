import { useEffect, useState } from 'react';
import { Archive, Check, Edit3, Hash, MessageCircle, Plus, Send, Trash2 } from 'lucide-react';
import { messagingNotifApi } from '../api/messagingNotifApi';
import { orgApi } from '../api/orgApi';
import Modal from '../components/Modal';
import Pagination from '../components/Pagination';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, hasAnyRole } from '../utils/formatters';

export default function MessagingPage() {
  const { user } = useAuth();
  const isAdmin = hasAnyRole(user, ['ADMIN']);

  const [channels, setChannels] = useState([]);
  const [showArchived, setShowArchived] = useState(false);
  const [channelSearch, setChannelSearch] = useState('');
  const [departments, setDepartments] = useState([]);
  const [employees, setEmployees] = useState([]);
  const [dmUnreadCount, setDmUnreadCount] = useState(0);

  // Active thread: { mode: 'channel', id, detail } | { mode: 'dm', employee }
  const [activeTarget, setActiveTarget] = useState(null);
  const [messagesPage, setMessagesPage] = useState(null);
  const [msgPageNum, setMsgPageNum] = useState(0);
  const [draft, setDraft] = useState('');
  const [editingMessage, setEditingMessage] = useState(null);

  // Create channel modal
  const [createChannelOpen, setCreateChannelOpen] = useState(false);
  const [channelForm, setChannelForm] = useState({
    name: '',
    slug: '',
    description: '',
    channelType: 'PUBLIC',
    departmentId: '',
  });

  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function loadSidebar() {
    try {
      const [chanRes, unreadRes, empRes, deptRes] = await Promise.all([
        messagingNotifApi.getChannels({
          size: 50,
          archived: showArchived,
          search: channelSearch || undefined,
        }),
        messagingNotifApi.getDirectUnreadCount(),
        orgApi.getEmployees({ size: 100 }),
        orgApi.getDepartments({ size: 50 }),
      ]);
      const channelList = chanRes?.content || [];
      setChannels(channelList);
      setDmUnreadCount(unreadRes?.unreadCount || 0);
      setEmployees((empRes?.content || []).filter((e) => e.id !== user?.id));
      setDepartments(deptRes?.content || []);

      if (!activeTarget && channelList.length > 0) {
        selectChannel(channelList[0].id);
      }
    } catch (err) {
      setError(err.message);
    }
  }

  useEffect(() => {
    loadSidebar();
  }, [showArchived]);

  async function selectChannel(channelId, targetPage = 0) {
    setError('');
    try {
      const [detail, msgs] = await Promise.all([
        messagingNotifApi.getChannel(channelId),
        messagingNotifApi.getChannelMessages(channelId, { page: targetPage, size: 20 }),
      ]);
      setActiveTarget({ mode: 'channel', id: channelId, detail });
      setMessagesPage(msgs);
      setMsgPageNum(targetPage);
    } catch (err) {
      setError(err.message);
    }
  }

  async function selectDirect(emp, targetPage = 0) {
    setError('');
    try {
      const msgs = await messagingNotifApi.getDirectThread(emp.id, { page: targetPage, size: 20 });
      setActiveTarget({ mode: 'dm', employee: emp });
      setMessagesPage(msgs);
      setMsgPageNum(targetPage);
    } catch (err) {
      setError(err.message);
    }
  }

  async function refreshActiveThread(targetPage = msgPageNum) {
    if (!activeTarget) return;
    if (activeTarget.mode === 'channel') {
      await selectChannel(activeTarget.id, targetPage);
    } else {
      await selectDirect(activeTarget.employee, targetPage);
    }
    const unread = await messagingNotifApi.getDirectUnreadCount();
    setDmUnreadCount(unread?.unreadCount || 0);
  }

  async function handleSendMessage(e) {
    e.preventDefault();
    if (!draft.trim() || !activeTarget) return;
    setError('');
    try {
      if (activeTarget.mode === 'channel') {
        await messagingNotifApi.sendChannelMessage(activeTarget.id, { content: draft.trim() });
      } else {
        await messagingNotifApi.sendDirectMessage({
          recipientId: activeTarget.employee.id,
          content: draft.trim(),
        });
      }
      setDraft('');
      await refreshActiveThread(0);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleCreateChannel(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      const created = await messagingNotifApi.createChannel({
        name: channelForm.name,
        slug: channelForm.slug || undefined,
        description: channelForm.description || undefined,
        channelType: channelForm.channelType,
        departmentId: channelForm.departmentId ? Number(channelForm.departmentId) : null,
      });
      setCreateChannelOpen(false);
      setChannelForm({ name: '', slug: '', description: '', channelType: 'PUBLIC', departmentId: '' });
      setNotice(`Channel #${created.slug} created.`);
      await loadSidebar();
      await selectChannel(created.id, 0);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleArchiveChannel(channelId) {
    setError('');
    try {
      await messagingNotifApi.archiveChannel(channelId);
      setNotice('Channel archived.');
      setActiveTarget(null);
      await loadSidebar();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleMarkRead(msgId) {
    try {
      await messagingNotifApi.markMessageRead(msgId);
      await refreshActiveThread(msgPageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleSaveEdit(e) {
    e.preventDefault();
    if (!editingMessage?.content.trim()) return;
    try {
      await messagingNotifApi.editMessage(editingMessage.id, editingMessage.content.trim());
      setEditingMessage(null);
      await refreshActiveThread(msgPageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleDeleteMessage(msgId) {
    try {
      await messagingNotifApi.deleteMessage(msgId);
      await refreshActiveThread(msgPageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  const messages = [...(messagesPage?.content || [])].reverse();
  const canArchiveActive =
    activeTarget?.mode === 'channel' &&
    !activeTarget.detail?.archived &&
    (activeTarget.detail?.createdBy?.id === user?.id || isAdmin);

  return (
    <div className="stack">
      {error && <div className="alert-error">{error}</div>}
      {notice && <div className="alert-success">{notice}</div>}

      <div className="messaging-layout">
        <aside className="card stack">
          <div className="space-between">
            <h3 style={{ margin: 0 }}>Channels</h3>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => setCreateChannelOpen(true)}
            >
              <Plus size={14} /> New
            </button>
          </div>

          <form
            className="row"
            onSubmit={(e) => {
              e.preventDefault();
              loadSidebar();
            }}
          >
            <input
              className="input"
              placeholder="Search channels..."
              value={channelSearch}
              onChange={(e) => setChannelSearch(e.target.value)}
            />
          </form>

          <label className="row" style={{ fontSize: '0.82rem', gap: '6px' }}>
            <input
              type="checkbox"
              checked={showArchived}
              onChange={(e) => setShowArchived(e.target.checked)}
            />
            Show archived channels
          </label>

          <div className="stack" style={{ gap: '6px' }}>
            {channels.map((ch) => (
              <button
                key={ch.id}
                type="button"
                className={`btn btn-sm ${
                  activeTarget?.mode === 'channel' && activeTarget.id === ch.id
                    ? 'btn-primary'
                    : 'btn-secondary'
                }`}
                style={{ justifyContent: 'space-between' }}
                onClick={() => selectChannel(ch.id, 0)}
              >
                <span>
                  <Hash size={13} style={{ marginRight: 4 }} />
                  {ch.name}
                </span>
                <span className="muted" style={{ fontSize: '0.72rem' }}>{ch.channelType}</span>
              </button>
            ))}
          </div>

          <div style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }} className="stack">
            <div className="space-between">
              <strong style={{ fontSize: '0.92rem' }}>Direct Messages</strong>
              {dmUnreadCount > 0 && (
                <span className="badge badge-primary">{dmUnreadCount} unread</span>
              )}
            </div>
            <div className="stack" style={{ gap: '6px', maxHeight: '240px', overflowY: 'auto' }}>
              {employees.map((emp) => (
                <button
                  key={emp.id}
                  type="button"
                  className={`btn btn-sm ${
                    activeTarget?.mode === 'dm' && activeTarget.employee.id === emp.id
                      ? 'btn-primary'
                      : 'btn-secondary'
                  }`}
                  style={{ justifyContent: 'flex-start' }}
                  onClick={() => selectDirect(emp, 0)}
                >
                  <MessageCircle size={13} /> {emp.firstName} {emp.lastName}
                </button>
              ))}
            </div>
          </div>
        </aside>

        <section className="card stack">
          {!activeTarget ? (
            <div className="muted">Select a channel or teammate on the left to start messaging.</div>
          ) : (
            <>
              <div className="space-between" style={{ borderBottom: '1px solid var(--border)', paddingBottom: 10 }}>
                <div>
                  <h3 style={{ margin: 0 }}>
                    {activeTarget.mode === 'channel'
                      ? `#${activeTarget.detail.slug} — ${activeTarget.detail.name}`
                      : `Direct Message with ${activeTarget.employee.firstName} ${activeTarget.employee.lastName}`}
                  </h3>
                  <div className="muted" style={{ fontSize: '0.84rem' }}>
                    {activeTarget.mode === 'channel'
                      ? activeTarget.detail.description || `${activeTarget.detail.channelType} channel`
                      : `${activeTarget.employee.jobTitle} · ${activeTarget.employee.email}`}
                  </div>
                </div>
                {canArchiveActive && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => handleArchiveChannel(activeTarget.id)}
                  >
                    <Archive size={14} /> Archive
                  </button>
                )}
              </div>

              <div className="stack" style={{ gap: '8px', minHeight: '240px' }}>
                {messages.length === 0 ? (
                  <div className="muted">No messages yet. Say hello!</div>
                ) : (
                  messages.map((m) => {
                    const isSender = m.sender?.id === user?.id;
                    const canDelete = isSender || isAdmin;
                    const canMarkRead =
                      activeTarget.mode === 'dm' && m.recipient?.id === user?.id && !m.readAt;

                    return (
                      <div key={m.id} className="subcard stack" style={{ gap: '6px' }}>
                        <div className="space-between">
                          <div style={{ fontSize: '0.85rem' }}>
                            <strong>{m.sender?.fullName}</strong>{' '}
                            <span className="muted" style={{ fontSize: '0.76rem' }}>
                              · {formatDateTime(m.createdAt)} {m.edited ? '(edited)' : ''}
                              {m.readAt ? ' · Read' : ''}
                            </span>
                          </div>
                          <div className="row" style={{ gap: '4px' }}>
                            {canMarkRead && (
                              <button
                                type="button"
                                className="btn btn-secondary btn-sm"
                                title="Mark read"
                                onClick={() => handleMarkRead(m.id)}
                              >
                                <Check size={12} /> Mark read
                              </button>
                            )}
                            {isSender && (
                              <button
                                type="button"
                                className="btn btn-ghost btn-sm"
                                title="Edit message"
                                onClick={() => setEditingMessage({ id: m.id, content: m.content })}
                              >
                                <Edit3 size={13} />
                              </button>
                            )}
                            {canDelete && (
                              <button
                                type="button"
                                className="btn btn-ghost btn-sm"
                                title="Delete message"
                                onClick={() => handleDeleteMessage(m.id)}
                              >
                                <Trash2 size={13} />
                              </button>
                            )}
                          </div>
                        </div>

                        {editingMessage?.id === m.id ? (
                          <form onSubmit={handleSaveEdit} className="row">
                            <input
                              className="input"
                              value={editingMessage.content}
                              onChange={(e) =>
                                setEditingMessage((prev) => ({ ...prev, content: e.target.value }))
                              }
                            />
                            <button type="submit" className="btn btn-primary btn-sm">Save</button>
                            <button
                              type="button"
                              className="btn btn-secondary btn-sm"
                              onClick={() => setEditingMessage(null)}
                            >
                              Cancel
                            </button>
                          </form>
                        ) : (
                          <div style={{ whiteSpace: 'pre-wrap' }}>{m.content}</div>
                        )}
                      </div>
                    );
                  })
                )}
              </div>

              <Pagination
                pageData={messagesPage}
                onPageChange={(next) => refreshActiveThread(next)}
              />

              {!(activeTarget.mode === 'channel' && activeTarget.detail?.archived) && (
                <form onSubmit={handleSendMessage} className="row">
                  <input
                    className="input"
                    placeholder={
                      activeTarget.mode === 'channel'
                        ? `Message #${activeTarget.detail.slug}...`
                        : `Message ${activeTarget.employee.firstName}...`
                    }
                    value={draft}
                    onChange={(e) => setDraft(e.target.value)}
                    required
                  />
                  <button type="submit" className="btn btn-primary">
                    <Send size={15} /> Send
                  </button>
                </form>
              )}
            </>
          )}
        </section>
      </div>

      {createChannelOpen && (
        <Modal title="Create Channel" onClose={() => setCreateChannelOpen(false)}>
          <form onSubmit={handleCreateChannel} className="stack">
            <input
              className="input"
              placeholder="Channel name (e.g. Engineering Updates)"
              value={channelForm.name}
              onChange={(e) => setChannelForm((f) => ({ ...f, name: e.target.value }))}
              required
            />
            <input
              className="input"
              placeholder="Optional slug (e.g. eng-updates)"
              value={channelForm.slug}
              onChange={(e) => setChannelForm((f) => ({ ...f, slug: e.target.value }))}
            />
            <textarea
              className="textarea"
              style={{ minHeight: '64px' }}
              placeholder="Description..."
              value={channelForm.description}
              onChange={(e) => setChannelForm((f) => ({ ...f, description: e.target.value }))}
            />
            <div className="row">
              <select
                className="select"
                value={channelForm.channelType}
                onChange={(e) => setChannelForm((f) => ({ ...f, channelType: e.target.value }))}
              >
                <option value="PUBLIC">PUBLIC</option>
                <option value="PRIVATE">PRIVATE</option>
                <option value="DEPARTMENT">DEPARTMENT</option>
              </select>
              <select
                className="select"
                value={channelForm.departmentId}
                onChange={(e) => setChannelForm((f) => ({ ...f, departmentId: e.target.value }))}
              >
                <option value="">No specific dept</option>
                {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
              </select>
            </div>
            <div className="row" style={{ justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setCreateChannelOpen(false)}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary">Create Channel</button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
}
