import { useEffect, useState } from 'react';
import { CheckCircle2, ClipboardList, FileCheck, XCircle } from 'lucide-react';
import { ticketingHrApi } from '../api/ticketingHrApi';
import Modal from '../components/Modal';
import Pagination from '../components/Pagination';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, hasAnyRole, statusBadgeClass } from '../utils/formatters';

const REQUEST_TYPES = ['LEAVE', 'REMOTE_WORK', 'REIMBURSEMENT', 'DOCUMENT', 'PAYROLL', 'OTHER'];
const REQUEST_STATUSES = ['PENDING', 'IN_REVIEW', 'APPROVED', 'REJECTED', 'CANCELLED'];

export default function HrRequestsPage() {
  const { user } = useAuth();
  const isHrStaff = hasAnyRole(user, ['HR_MANAGER', 'ADMIN']);

  const [tab, setTab] = useState('mine'); // mine | queue
  const [pageNum, setPageNum] = useState(0);
  const [requestsPage, setRequestsPage] = useState(null);
  const [filters, setFilters] = useState({ search: '', requestType: '', status: '' });

  // Create form
  const [requestType, setRequestType] = useState('DOCUMENT');
  const [subject, setSubject] = useState('');
  const [details, setDetails] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  // Detail & review modal
  const [activeRequest, setActiveRequest] = useState(null);
  const [reviewerNotes, setReviewerNotes] = useState('');

  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function loadRequests(targetPage = pageNum) {
    setError('');
    try {
      const params = {
        page: targetPage,
        size: 10,
        search: filters.search || undefined,
        requestType: filters.requestType || undefined,
        status: filters.status || undefined,
      };
      const data =
        tab === 'queue' && isHrStaff
          ? await ticketingHrApi.getHrRequestsQueue(params)
          : await ticketingHrApi.getMyHrRequests(params);
      setRequestsPage(data);
    } catch (err) {
      setError(err.message);
    }
  }

  useEffect(() => {
    loadRequests(pageNum);
  }, [tab, pageNum, filters.requestType, filters.status]);

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await ticketingHrApi.createHrRequest({
        requestType,
        subject,
        details,
        startDate: startDate || null,
        endDate: endDate || null,
      });
      setSubject('');
      setDetails('');
      setStartDate('');
      setEndDate('');
      setNotice('HR request submitted.');
      setPageNum(0);
      await loadRequests(0);
    } catch (err) {
      setError(err.message);
    }
  }

  async function openDetail(id) {
    try {
      const req = await ticketingHrApi.getHrRequest(id);
      setActiveRequest(req);
      setReviewerNotes(req.reviewerNotes || '');
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleCancel(id) {
    setError('');
    setNotice('');
    try {
      await ticketingHrApi.cancelHrRequest(id);
      setNotice('HR request cancelled.');
      if (activeRequest?.id === id) setActiveRequest(null);
      await loadRequests(pageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleReview(id, decision) {
    setError('');
    setNotice('');
    try {
      const updated = await ticketingHrApi.reviewHrRequest(id, {
        decision,
        reviewerNotes: reviewerNotes || undefined,
      });
      setActiveRequest(updated);
      setNotice(`HR request marked ${decision}.`);
      await loadRequests(pageNum);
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
          <h3 style={{ margin: 0 }}>New HR Service Request</h3>
          <ClipboardList size={18} />
        </div>
        <form onSubmit={handleSubmit} className="stack">
          <div className="row" style={{ flexWrap: 'wrap' }}>
            <select
              className="select"
              style={{ width: 'auto' }}
              value={requestType}
              onChange={(e) => setRequestType(e.target.value)}
            >
              {REQUEST_TYPES.map((t) => <option key={t} value={t}>{t}</option>)}
            </select>
            <input
              className="input"
              style={{ flex: '1 1 240px' }}
              placeholder="Subject (e.g. Employment verification letter)"
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              required
            />
          </div>
          <textarea
            className="textarea"
            placeholder="Request details..."
            value={details}
            onChange={(e) => setDetails(e.target.value)}
            required
          />
          <div className="row" style={{ flexWrap: 'wrap', justifyContent: 'space-between' }}>
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <label className="muted" style={{ fontSize: '0.84rem' }}>Optional Dates:</label>
              <input type="date" className="input" style={{ width: 'auto' }} value={startDate} onChange={(e) => setStartDate(e.target.value)} />
              <input type="date" className="input" style={{ width: 'auto' }} value={endDate} onChange={(e) => setEndDate(e.target.value)} />
            </div>
            <button type="submit" className="btn btn-primary">Submit HR Request</button>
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
              My HR Requests
            </button>
            {isHrStaff && (
              <button
                type="button"
                className={`btn btn-sm ${tab === 'queue' ? 'btn-primary' : 'btn-secondary'}`}
                onClick={() => {
                  setTab('queue');
                  setPageNum(0);
                }}
              >
                <FileCheck size={14} /> HR Review Queue
              </button>
            )}
          </div>

          <form
            className="row"
            style={{ flexWrap: 'wrap' }}
            onSubmit={(e) => {
              e.preventDefault();
              setPageNum(0);
              loadRequests(0);
            }}
          >
            <input
              className="input"
              style={{ width: '180px' }}
              placeholder="Search subject..."
              value={filters.search}
              onChange={(e) => setFilters((f) => ({ ...f, search: e.target.value }))}
            />
            <select
              className="select"
              style={{ width: 'auto' }}
              value={filters.requestType}
              onChange={(e) => {
                setPageNum(0);
                setFilters((f) => ({ ...f, requestType: e.target.value }));
              }}
            >
              <option value="">All Types</option>
              {REQUEST_TYPES.map((t) => <option key={t} value={t}>{t}</option>)}
            </select>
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
              {REQUEST_STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
            </select>
            <button type="submit" className="btn btn-secondary btn-sm">Filter</button>
          </form>
        </div>

        {(requestsPage?.content || []).length === 0 ? (
          <div className="muted">No HR requests found.</div>
        ) : (
          requestsPage.content.map((req) => (
            <div key={req.id} className="subcard space-between" style={{ flexWrap: 'wrap', gap: '8px' }}>
              <div>
                <button type="button" className="btn-link" onClick={() => openDetail(req.id)}>
                  <strong>{req.requestNumber}: {req.subject}</strong>
                </button>
                <div className="muted" style={{ fontSize: '0.84rem' }}>
                  {req.requestType} · {req.employeeName} ({req.employeeCode}) · {formatDateTime(req.createdAt)}
                </div>
              </div>
              <div className="row">
                <span className={`badge ${statusBadgeClass(req.status)}`}>{req.status}</span>
                <button type="button" className="btn btn-secondary btn-sm" onClick={() => openDetail(req.id)}>
                  Details
                </button>
                {req.employeeId === user?.id && (req.status === 'PENDING' || req.status === 'IN_REVIEW') && (
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => handleCancel(req.id)}>
                    Cancel
                  </button>
                )}
              </div>
            </div>
          ))
        )}
        <Pagination pageData={requestsPage} onPageChange={setPageNum} />
      </section>

      {activeRequest && (
        <Modal
          title={`${activeRequest.requestNumber}: ${activeRequest.subject}`}
          onClose={() => setActiveRequest(null)}
        >
          <div className="stack">
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <span className="badge badge-primary">{activeRequest.requestType}</span>
              <span className={`badge ${statusBadgeClass(activeRequest.status)}`}>{activeRequest.status}</span>
            </div>
            <div className="muted" style={{ fontSize: '0.84rem' }}>
              Employee: {activeRequest.employeeName} ({activeRequest.employeeCode}) · Dept: {activeRequest.departmentCode || '—'}
            </div>
            {(activeRequest.startDate || activeRequest.endDate) && (
              <div style={{ fontSize: '0.88rem' }}>
                <strong>Dates:</strong> {activeRequest.startDate || '—'} to {activeRequest.endDate || '—'}
              </div>
            )}
            <p style={{ margin: 0, whiteSpace: 'pre-wrap' }}>{activeRequest.details}</p>

            {activeRequest.reviewerNotes && (
              <div className="subcard">
                <strong>Reviewer Notes ({activeRequest.reviewerName}):</strong>
                <div>{activeRequest.reviewerNotes}</div>
              </div>
            )}

            {isHrStaff && (activeRequest.status === 'PENDING' || activeRequest.status === 'IN_REVIEW') && (
              <div className="stack" style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }}>
                <textarea
                  className="textarea"
                  style={{ minHeight: '64px' }}
                  placeholder="Reviewer notes..."
                  value={reviewerNotes}
                  onChange={(e) => setReviewerNotes(e.target.value)}
                />
                <div className="row" style={{ flexWrap: 'wrap' }}>
                  {activeRequest.status === 'PENDING' && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => handleReview(activeRequest.id, 'IN_REVIEW')}
                    >
                      Mark In Review
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={() => handleReview(activeRequest.id, 'APPROVED')}
                  >
                    <CheckCircle2 size={14} /> Approve
                  </button>
                  <button
                    type="button"
                    className="btn btn-danger btn-sm"
                    onClick={() => handleReview(activeRequest.id, 'REJECTED')}
                  >
                    <XCircle size={14} /> Reject
                  </button>
                </div>
              </div>
            )}
          </div>
        </Modal>
      )}
    </div>
  );
}
