import { useEffect, useState } from 'react';
import { LifeBuoy, MessageSquarePlus, ShieldAlert } from 'lucide-react';
import { orgApi } from '../api/orgApi';
import { ticketingHrApi } from '../api/ticketingHrApi';
import Modal from '../components/Modal';
import Pagination from '../components/Pagination';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, hasAnyRole, statusBadgeClass } from '../utils/formatters';

const CATEGORIES = ['IT_SUPPORT', 'FACILITIES', 'ACCESS', 'HARDWARE', 'OTHER'];
const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
const STATUSES = ['OPEN', 'IN_PROGRESS', 'WAITING_ON_USER', 'RESOLVED', 'CLOSED'];

const ALLOWED_STATUS_TRANSITIONS = {
  OPEN: ['IN_PROGRESS', 'WAITING_ON_USER', 'RESOLVED'],
  IN_PROGRESS: ['WAITING_ON_USER', 'RESOLVED'],
  WAITING_ON_USER: ['IN_PROGRESS', 'RESOLVED'],
  RESOLVED: ['CLOSED', 'IN_PROGRESS'],
  CLOSED: [],
};

export default function TicketingPage() {
  const { user } = useAuth();
  const isStaff = hasAnyRole(user, ['SUPPORT_AGENT', 'ADMIN']);

  const [tab, setTab] = useState('mine'); // mine | queue
  const [departments, setDepartments] = useState([]);
  const [employees, setEmployees] = useState([]);
  const [pageNum, setPageNum] = useState(0);
  const [ticketsPage, setTicketsPage] = useState(null);
  const [filters, setFilters] = useState({
    search: '',
    status: '',
    priority: '',
    category: '',
    unassignedOnly: false,
  });

  // New ticket form
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState('IT_SUPPORT');
  const [priority, setPriority] = useState('MEDIUM');
  const [departmentId, setDepartmentId] = useState('');

  // Detail modal + comments
  const [activeTicket, setActiveTicket] = useState(null);
  const [commentsPage, setCommentsPage] = useState(null);
  const [commentPageNum, setCommentPageNum] = useState(0);
  const [commentContent, setCommentContent] = useState('');
  const [internalNote, setInternalNote] = useState(false);

  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    Promise.all([
      orgApi.getDepartments({ size: 50 }),
      orgApi.getEmployees({ size: 100 }),
    ])
      .then(([deptRes, empRes]) => {
        setDepartments(deptRes?.content || []);
        setEmployees(empRes?.content || []);
      })
      .catch(() => {});
  }, []);

  async function loadTickets(targetPage = pageNum) {
    setError('');
    try {
      const params = {
        page: targetPage,
        size: 10,
        search: filters.search || undefined,
        status: filters.status || undefined,
        priority: filters.priority || undefined,
        category: filters.category || undefined,
        unassignedOnly: tab === 'queue' && filters.unassignedOnly ? true : undefined,
      };
      const data =
        tab === 'queue' && isStaff
          ? await ticketingHrApi.getTicketsQueue(params)
          : await ticketingHrApi.getMyTickets(params);
      setTicketsPage(data);
    } catch (err) {
      setError(err.message);
    }
  }

  useEffect(() => {
    loadTickets(pageNum);
  }, [tab, pageNum, filters.status, filters.priority, filters.category, filters.unassignedOnly]);

  async function openTicketDetail(ticketId, cPage = 0) {
    setError('');
    try {
      const [detail, comments] = await Promise.all([
        ticketingHrApi.getTicket(ticketId),
        ticketingHrApi.getTicketComments(ticketId, { page: cPage, size: 10 }),
      ]);
      setActiveTicket(detail);
      setCommentsPage(comments);
      setCommentPageNum(cPage);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleCreateTicket(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await ticketingHrApi.createTicket({
        title,
        description,
        category,
        priority,
        departmentId: departmentId ? Number(departmentId) : null,
      });
      setTitle('');
      setDescription('');
      setNotice('Support ticket created.');
      setPageNum(0);
      await loadTickets(0);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleAssign(ticketId, assigneeId) {
    try {
      const updated = await ticketingHrApi.assignTicket(ticketId, Number(assigneeId));
      setActiveTicket(updated);
      setNotice(`Ticket ${updated.ticketNumber} assigned.`);
      await loadTickets(pageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handlePriority(ticketId, nextPriority) {
    try {
      const updated = await ticketingHrApi.updateTicketPriority(ticketId, nextPriority);
      setActiveTicket(updated);
      await loadTickets(pageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleStatus(ticketId, nextStatus) {
    try {
      const updated = await ticketingHrApi.updateTicketStatus(ticketId, nextStatus);
      setActiveTicket(updated);
      await loadTickets(pageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleAddComment(e) {
    e.preventDefault();
    if (!commentContent.trim() || !activeTicket) return;
    try {
      await ticketingHrApi.addTicketComment(activeTicket.id, {
        content: commentContent.trim(),
        internalNote: isStaff ? internalNote : false,
      });
      setCommentContent('');
      setInternalNote(false);
      await openTicketDetail(activeTicket.id, commentPageNum);
      await loadTickets(pageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="stack">
      {error && <div className="alert-error">{error}</div>}
      {notice && <div className="alert-success">{notice}</div>}

      <section className="card stack">
        <div className="space-between">
          <h3 style={{ margin: 0 }}>Submit a Support Ticket</h3>
          <LifeBuoy size={18} />
        </div>
        <form onSubmit={handleCreateTicket} className="stack">
          <input
            className="input"
            placeholder="Ticket title (e.g. VPN access issue)"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
          />
          <textarea
            className="textarea"
            placeholder="Describe the issue or request in detail..."
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            required
          />
          <div className="row" style={{ flexWrap: 'wrap', justifyContent: 'space-between' }}>
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <select className="select" style={{ width: 'auto' }} value={category} onChange={(e) => setCategory(e.target.value)}>
                {CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
              <select className="select" style={{ width: 'auto' }} value={priority} onChange={(e) => setPriority(e.target.value)}>
                {PRIORITIES.map((p) => <option key={p} value={p}>{p}</option>)}
              </select>
              <select className="select" style={{ width: 'auto' }} value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
                <option value="">General / Any Dept</option>
                {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
              </select>
            </div>
            <button type="submit" className="btn btn-primary">Submit Ticket</button>
          </div>
        </form>
      </section>

      <section className="card stack">
        <div className="space-between" style={{ flexWrap: 'wrap', gap: '10px' }}>
          <div className="row">
            <button
              type="button"
              className={`btn btn-sm ${tab === 'mine' ? 'btn-primary' : 'btn-secondary'}`}
              onClick={() => {
                setTab('mine');
                setPageNum(0);
              }}
            >
              My Tickets
            </button>
            {isStaff && (
              <button
                type="button"
                className={`btn btn-sm ${tab === 'queue' ? 'btn-primary' : 'btn-secondary'}`}
                onClick={() => {
                  setTab('queue');
                  setPageNum(0);
                }}
              >
                <ShieldAlert size={14} /> Support Queue
              </button>
            )}
          </div>

          <form
            className="row"
            style={{ flexWrap: 'wrap' }}
            onSubmit={(e) => {
              e.preventDefault();
              setPageNum(0);
              loadTickets(0);
            }}
          >
            <input
              className="input"
              style={{ width: '180px' }}
              placeholder="Search tickets..."
              value={filters.search}
              onChange={(e) => setFilters((f) => ({ ...f, search: e.target.value }))}
            />
            <select
              className="select"
              style={{ width: 'auto' }}
              value={filters.status}
              onChange={(e) => {
                setPageNum(0);
                setFilters((f) => ({ ...f, status: e.target.value }));
              }}
            >
              <option value="">All Statuses</option>
              {STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
            </select>
            <select
              className="select"
              style={{ width: 'auto' }}
              value={filters.priority}
              onChange={(e) => {
                setPageNum(0);
                setFilters((f) => ({ ...f, priority: e.target.value }));
              }}
            >
              <option value="">All Priorities</option>
              {PRIORITIES.map((p) => <option key={p} value={p}>{p}</option>)}
            </select>
            <select
              className="select"
              style={{ width: 'auto' }}
              value={filters.category}
              onChange={(e) => {
                setPageNum(0);
                setFilters((f) => ({ ...f, category: e.target.value }));
              }}
            >
              <option value="">All Categories</option>
              {CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
            </select>
            {tab === 'queue' && isStaff && (
              <label className="row" style={{ gap: '6px', fontSize: '0.84rem' }}>
                <input
                  type="checkbox"
                  checked={filters.unassignedOnly}
                  onChange={(e) => {
                    setPageNum(0);
                    setFilters((f) => ({ ...f, unassignedOnly: e.target.checked }));
                  }}
                />
                Unassigned only
              </label>
            )}
            <button type="submit" className="btn btn-secondary btn-sm">Filter</button>
          </form>
        </div>

        {(ticketsPage?.content || []).length === 0 ? (
          <div className="muted">No tickets found.</div>
        ) : (
          ticketsPage.content.map((t) => (
            <div key={t.id} className="subcard space-between" style={{ flexWrap: 'wrap', gap: '10px' }}>
              <div>
                <button
                  type="button"
                  className="btn-link"
                  onClick={() => openTicketDetail(t.id, 0)}
                >
                  <strong>{t.ticketNumber}: {t.title}</strong>
                </button>
                <div className="muted" style={{ fontSize: '0.84rem' }}>
                  {t.category} · Reporter: {t.reporter?.fullName} · Assignee: {t.assignee?.fullName || 'Unassigned'} · {t.commentCount} comments
                </div>
              </div>
              <div className="row">
                <span className={`badge ${statusBadgeClass(t.priority)}`}>{t.priority}</span>
                <span className={`badge ${statusBadgeClass(t.status)}`}>{t.status}</span>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => openTicketDetail(t.id, 0)}
                >
                  Open
                </button>
              </div>
            </div>
          ))
        )}
        <Pagination pageData={ticketsPage} onPageChange={setPageNum} />
      </section>

      {activeTicket && (
        <Modal
          title={`${activeTicket.ticketNumber}: ${activeTicket.title}`}
          onClose={() => setActiveTicket(null)}
          maxWidth="680px"
        >
          <div className="stack">
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <span className={`badge ${statusBadgeClass(activeTicket.status)}`}>{activeTicket.status}</span>
              <span className={`badge ${statusBadgeClass(activeTicket.priority)}`}>{activeTicket.priority}</span>
              <span className="badge">{activeTicket.category}</span>
              {activeTicket.department && <span className="badge">{activeTicket.department.name}</span>}
            </div>

            <div className="muted" style={{ fontSize: '0.84rem' }}>
              Reporter: {activeTicket.reporter?.fullName} · Assignee:{' '}
              {activeTicket.assignee?.fullName || 'Unassigned'} · Created: {formatDateTime(activeTicket.createdAt)}
            </div>

            <p style={{ margin: 0, whiteSpace: 'pre-wrap' }}>{activeTicket.description}</p>

            {isStaff && (
              <div className="subcard stack" style={{ gap: '8px' }}>
                <strong style={{ fontSize: '0.88rem' }}>Support Triage Controls</strong>
                <div className="row" style={{ flexWrap: 'wrap', gap: '8px' }}>
                  <select
                    className="select select-sm"
                    style={{ width: 'auto' }}
                    value={activeTicket.assignee?.id || ''}
                    onChange={(e) => e.target.value && handleAssign(activeTicket.id, e.target.value)}
                  >
                    <option value="">Assign agent...</option>
                    {employees.map((emp) => (
                      <option key={emp.id} value={emp.id}>
                        {emp.firstName} {emp.lastName} ({emp.role?.name})
                      </option>
                    ))}
                  </select>

                  <select
                    className="select select-sm"
                    style={{ width: 'auto' }}
                    value={activeTicket.priority}
                    onChange={(e) => handlePriority(activeTicket.id, e.target.value)}
                  >
                    {PRIORITIES.map((p) => <option key={p} value={p}>{p}</option>)}
                  </select>

                  {(ALLOWED_STATUS_TRANSITIONS[activeTicket.status] || []).map((nextStatus) => (
                    <button
                      key={nextStatus}
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => handleStatus(activeTicket.id, nextStatus)}
                    >
                      Move to {nextStatus}
                    </button>
                  ))}
                </div>
              </div>
            )}

            <div className="stack" style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }}>
              <strong>Comments</strong>
              {(commentsPage?.content || []).length === 0 ? (
                <div className="muted">No comments on this ticket yet.</div>
              ) : (
                commentsPage.content.map((c) => (
                  <div
                    key={c.id}
                    className="subcard"
                    style={c.internalNote ? { borderColor: '#f59e0b', background: '#fffbeb' } : undefined}
                  >
                    <div className="space-between" style={{ fontSize: '0.82rem' }}>
                      <strong>{c.author?.fullName}</strong>
                      <div className="row">
                        {c.internalNote && <span className="badge badge-warning">Internal Note</span>}
                        <span className="muted">{formatDateTime(c.createdAt)}</span>
                      </div>
                    </div>
                    <div style={{ marginTop: 4 }}>{c.content}</div>
                  </div>
                ))
              )}

              <Pagination
                pageData={commentsPage}
                onPageChange={(next) => openTicketDetail(activeTicket.id, next)}
              />

              <form onSubmit={handleAddComment} className="stack" style={{ gap: '8px' }}>
                <textarea
                  className="textarea"
                  style={{ minHeight: '64px' }}
                  placeholder="Add an update or reply..."
                  value={commentContent}
                  onChange={(e) => setCommentContent(e.target.value)}
                  required
                />
                <div className="space-between">
                  {isStaff ? (
                    <label className="row" style={{ gap: '6px', fontSize: '0.84rem' }}>
                      <input
                        type="checkbox"
                        checked={internalNote}
                        onChange={(e) => setInternalNote(e.target.checked)}
                      />
                      Internal staff note
                    </label>
                  ) : (
                    <span />
                  )}
                  <button type="submit" className="btn btn-primary btn-sm">
                    <MessageSquarePlus size={14} /> Post Comment
                  </button>
                </div>
              </form>
            </div>
          </div>
        </Modal>
      )}
    </div>
  );
}
