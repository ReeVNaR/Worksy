import { useEffect, useState } from 'react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function WorkspacePage() {
  const { user } = useAuth();
  const role = user?.role?.name || '';
  const isSupport = role === 'SUPPORT_AGENT' || role === 'ADMIN';
  const isManagerOrHr = role === 'HR_MANAGER' || role === 'ADMIN' || role === 'DEPT_MANAGER' || role === 'MANAGER';

  const [tab, setTab] = useState('leave');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  // Leave state
  const [balances, setBalances] = useState([]);
  const [myLeaves, setMyLeaves] = useState([]);
  const [pendingApprovals, setPendingApprovals] = useState([]);
  const [leaveForm, setLeaveForm] = useState({
    leaveType: 'ANNUAL',
    startDate: '',
    endDate: '',
    reason: '',
  });

  // Ticket state
  const [tickets, setTickets] = useState([]);
  const [ticketForm, setTicketForm] = useState({
    title: '',
    description: '',
    category: 'IT_SUPPORT',
    priority: 'MEDIUM',
  });

  // Messaging state
  const [channels, setChannels] = useState([]);
  const [selectedChannel, setSelectedChannel] = useState(null);
  const [channelMessages, setChannelMessages] = useState([]);
  const [messageText, setMessageText] = useState('');

  async function loadLeaveData() {
    const year = new Date().getFullYear();
    const [bal, mine] = await Promise.all([
      apiRequest(`/api/v1/leaves/balances/me?year=${year}`),
      apiRequest('/api/v1/leaves/me?size=20'),
    ]);
    setBalances(bal || []);
    setMyLeaves(mine?.content || []);
    if (isManagerOrHr) {
      const pending = await apiRequest('/api/v1/leaves/pending-approvals?size=20');
      setPendingApprovals(pending?.content || []);
    }
  }

  async function loadTickets() {
    const endpoint = isSupport ? '/api/v1/tickets?size=20' : '/api/v1/tickets/me?size=20';
    const data = await apiRequest(endpoint);
    setTickets(data?.content || []);
  }

  async function loadChannels() {
    const data = await apiRequest('/api/v1/channels?size=30');
    const list = data?.content || [];
    setChannels(list);
    if (list.length > 0 && !selectedChannel) {
      selectChannel(list[0]);
    }
  }

  async function selectChannel(channel) {
    setSelectedChannel(channel);
    const msgs = await apiRequest(`/api/v1/channels/${channel.id}/messages?size=50`);
    setChannelMessages(msgs?.content || []);
  }

  useEffect(() => {
    setError('');
    setNotice('');
    if (tab === 'leave') loadLeaveData().catch((e) => setError(e.message));
    if (tab === 'tickets') loadTickets().catch((e) => setError(e.message));
    if (tab === 'channels') loadChannels().catch((e) => setError(e.message));
  }, [tab]);

  async function handleApplyLeave(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await apiRequest('/api/v1/leaves', {
        method: 'POST',
        body: JSON.stringify(leaveForm),
      });
      setLeaveForm({ leaveType: 'ANNUAL', startDate: '', endDate: '', reason: '' });
      setNotice('Leave request submitted.');
      await loadLeaveData();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleReviewLeave(id, decision) {
    setError('');
    try {
      await apiRequest(`/api/v1/leaves/${id}/review`, {
        method: 'PATCH',
        body: JSON.stringify({ decision }),
      });
      await loadLeaveData();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleCancelLeave(id) {
    setError('');
    try {
      await apiRequest(`/api/v1/leaves/${id}/cancel`, { method: 'PATCH' });
      await loadLeaveData();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleCreateTicket(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await apiRequest('/api/v1/tickets', {
        method: 'POST',
        body: JSON.stringify(ticketForm),
      });
      setTicketForm({ title: '', description: '', category: 'IT_SUPPORT', priority: 'MEDIUM' });
      setNotice('Ticket submitted.');
      await loadTickets();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleTicketStatus(id, status) {
    setError('');
    try {
      await apiRequest(`/api/v1/tickets/${id}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      });
      await loadTickets();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleSendChannelMessage(e) {
    e.preventDefault();
    if (!selectedChannel || !messageText.trim()) return;
    setError('');
    try {
      await apiRequest(`/api/v1/channels/${selectedChannel.id}/messages`, {
        method: 'POST',
        body: JSON.stringify({ content: messageText }),
      });
      setMessageText('');
      await selectChannel(selectedChannel);
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="stack">
      <div className="tab-bar">
        {[
          { id: 'leave', label: 'Leave Management' },
          { id: 'tickets', label: isSupport ? 'Helpdesk Queue' : 'My Tickets' },
          { id: 'channels', label: 'Channels' },
        ].map((item) => (
          <button
            key={item.id}
            type="button"
            className={`btn ${tab === item.id ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setTab(item.id)}
          >
            {item.label}
          </button>
        ))}
      </div>

      {error && <div className="alert-error">{error}</div>}
      {notice && <div className="alert-success">{notice}</div>}

      {tab === 'leave' && (
        <div className="stack">
          <div className="grid-3">
            {balances.map((b) => (
              <div key={b.id} className="card">
                <div className="space-between">
                  <strong>{b.leaveType}</strong>
                  <span className="badge badge-primary">{b.remainingDays} left</span>
                </div>
                <div className="muted" style={{ marginTop: 6 }}>
                  Allocated {b.allocatedDays} · Used {b.usedDays} · Pending {b.pendingDays}
                </div>
              </div>
            ))}
          </div>

          <form onSubmit={handleApplyLeave} className="card stack">
            <strong>Apply for Leave</strong>
            <div className="grid-3">
              <select
                className="select"
                value={leaveForm.leaveType}
                onChange={(e) => setLeaveForm({ ...leaveForm, leaveType: e.target.value })}
              >
                <option value="ANNUAL">ANNUAL</option>
                <option value="SICK">SICK</option>
                <option value="CASUAL">CASUAL</option>
                <option value="UNPAID">UNPAID</option>
              </select>
              <input
                type="date"
                className="input"
                value={leaveForm.startDate}
                onChange={(e) => setLeaveForm({ ...leaveForm, startDate: e.target.value })}
                required
              />
              <input
                type="date"
                className="input"
                value={leaveForm.endDate}
                onChange={(e) => setLeaveForm({ ...leaveForm, endDate: e.target.value })}
                required
              />
            </div>
            <input
              className="input"
              placeholder="Reason for leave"
              value={leaveForm.reason}
              onChange={(e) => setLeaveForm({ ...leaveForm, reason: e.target.value })}
              required
            />
            <div>
              <button type="submit" className="btn btn-primary">Submit Request</button>
            </div>
          </form>

          {pendingApprovals.length > 0 && (
            <div className="card stack">
              <strong>Pending Team Approvals</strong>
              {pendingApprovals.map((req) => (
                <div key={req.id} className="space-between" style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }}>
                  <div>
                    <strong>{req.employeeName}</strong> · {req.leaveType} ({req.startDate} → {req.endDate}, {req.totalDays}d)
                    <div className="muted">{req.reason}</div>
                  </div>
                  <div className="row">
                    <button type="button" className="btn btn-primary" onClick={() => handleReviewLeave(req.id, 'APPROVED')}>
                      Approve
                    </button>
                    <button type="button" className="btn btn-secondary" onClick={() => handleReviewLeave(req.id, 'REJECTED')}>
                      Reject
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          <div className="card stack">
            <strong>My Leave Requests</strong>
            {myLeaves.length === 0 ? (
              <span className="muted">No leave requests yet.</span>
            ) : (
              myLeaves.map((req) => (
                <div key={req.id} className="space-between" style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }}>
                  <div>
                    <strong>{req.leaveType}</strong> · {req.startDate} → {req.endDate} ({req.totalDays}d)
                    <div className="muted">{req.reason}</div>
                  </div>
                  <div className="row">
                    <span className={`badge ${req.status === 'APPROVED' ? 'badge-success' : req.status === 'PENDING' ? 'badge-warning' : ''}`}>
                      {req.status}
                    </span>
                    {req.status === 'PENDING' && (
                      <button type="button" className="btn btn-secondary" onClick={() => handleCancelLeave(req.id)}>
                        Cancel
                      </button>
                    )}
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {tab === 'tickets' && (
        <div className="stack">
          <form onSubmit={handleCreateTicket} className="card stack">
            <strong>Submit Helpdesk Ticket</strong>
            <div className="grid-2">
              <input
                className="input"
                placeholder="Subject"
                value={ticketForm.title}
                onChange={(e) => setTicketForm({ ...ticketForm, title: e.target.value })}
                required
              />
              <div className="row">
                <select
                  className="select"
                  value={ticketForm.category}
                  onChange={(e) => setTicketForm({ ...ticketForm, category: e.target.value })}
                >
                  <option value="IT_SUPPORT">IT_SUPPORT</option>
                  <option value="ACCESS">ACCESS</option>
                  <option value="HARDWARE">HARDWARE</option>
                  <option value="FACILITIES">FACILITIES</option>
                  <option value="OTHER">OTHER</option>
                </select>
                <select
                  className="select"
                  value={ticketForm.priority}
                  onChange={(e) => setTicketForm({ ...ticketForm, priority: e.target.value })}
                >
                  <option value="LOW">LOW</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="HIGH">HIGH</option>
                  <option value="URGENT">URGENT</option>
                </select>
              </div>
            </div>
            <textarea
              className="textarea"
              rows={2}
              placeholder="Describe the issue..."
              value={ticketForm.description}
              onChange={(e) => setTicketForm({ ...ticketForm, description: e.target.value })}
              required
            />
            <div>
              <button type="submit" className="btn btn-primary">Submit Ticket</button>
            </div>
          </form>

          <div className="card stack">
            <strong>{isSupport ? 'Support Queue' : 'My Tickets'}</strong>
            {tickets.length === 0 ? (
              <span className="muted">No tickets found.</span>
            ) : (
              tickets.map((t) => (
                <div key={t.id} className="space-between" style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }}>
                  <div>
                    <strong>{t.ticketNumber}</strong> · {t.title}
                    <div className="muted">{t.category} · {t.priority} · Reporter: {t.reporter?.fullName}</div>
                  </div>
                  <div className="row">
                    <span className="badge badge-primary">{t.status}</span>
                    {isSupport && t.status === 'OPEN' && (
                      <button type="button" className="btn btn-secondary" onClick={() => handleTicketStatus(t.id, 'IN_PROGRESS')}>
                        Start
                      </button>
                    )}
                    {isSupport && (t.status === 'IN_PROGRESS' || t.status === 'OPEN') && (
                      <button type="button" className="btn btn-primary" onClick={() => handleTicketStatus(t.id, 'RESOLVED')}>
                        Resolve
                      </button>
                    )}
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {tab === 'channels' && (
        <div className="grid-2" style={{ gridTemplateColumns: '260px 1fr' }}>
          <div className="card stack">
            <strong>Channels</strong>
            {channels.map((ch) => (
              <button
                key={ch.id}
                type="button"
                className={`btn ${selectedChannel?.id === ch.id ? 'btn-primary' : 'btn-secondary'}`}
                style={{ justifyContent: 'flex-start' }}
                onClick={() => selectChannel(ch)}
              >
                # {ch.name}
              </button>
            ))}
          </div>

          <div className="card stack">
            <strong>{selectedChannel ? `# ${selectedChannel.name}` : 'Select a channel'}</strong>
            <div className="stack" style={{ maxHeight: 320, overflowY: 'auto' }}>
              {channelMessages.length === 0 ? (
                <span className="muted">No messages yet.</span>
              ) : (
                channelMessages.map((m) => (
                  <div key={m.id} style={{ background: '#f8fafc', padding: '8px 12px', borderRadius: 8 }}>
                    <div className="space-between">
                      <strong style={{ fontSize: '0.85rem' }}>{m.sender?.fullName}</strong>
                      <span className="muted" style={{ fontSize: '0.75rem' }}>
                        {new Date(m.createdAt).toLocaleTimeString()}
                      </span>
                    </div>
                    <div>{m.content}</div>
                  </div>
                ))
              )}
            </div>
            {selectedChannel && (
              <form onSubmit={handleSendChannelMessage} className="row">
                <input
                  className="input"
                  style={{ flex: 1 }}
                  placeholder={`Message #${selectedChannel.name}`}
                  value={messageText}
                  onChange={(e) => setMessageText(e.target.value)}
                />
                <button type="submit" className="btn btn-primary">Send</button>
              </form>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
