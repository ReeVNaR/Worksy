import { useEffect, useState } from 'react';
import { Calendar, CheckCircle2, Clock, LogOut, Users, XCircle } from 'lucide-react';
import { attendanceLeaveApi } from '../api/attendanceLeaveApi';
import Pagination from '../components/Pagination';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, formatMinutes, hasAnyRole, statusBadgeClass } from '../utils/formatters';

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

function monthStartIso() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`;
}

export default function AttendanceLeavePage() {
  const { user } = useAuth();
  const canSeeTeamOrReview = hasAnyRole(user, ['ADMIN', 'HR_MANAGER', 'DEPT_MANAGER', 'MANAGER']);
  const currentYear = new Date().getFullYear();

  // Attendance state
  const [workMode, setWorkMode] = useState('HYBRID');
  const [fromDate, setFromDate] = useState(monthStartIso());
  const [toDate, setToDate] = useState(todayIso());
  const [attendanceHistory, setAttendanceHistory] = useState(null);
  const [teamDate, setTeamDate] = useState(todayIso());
  const [teamAttendance, setTeamAttendance] = useState([]);
  const [teamForbidden, setTeamForbidden] = useState(false);

  // Leave state
  const [leaveYear, setLeaveYear] = useState(currentYear);
  const [balances, setBalances] = useState([]);
  const [leaveStatusFilter, setLeaveStatusFilter] = useState('');
  const [leavePageNum, setLeavePageNum] = useState(0);
  const [myLeavesPage, setMyLeavesPage] = useState(null);
  const [pendingPageNum, setPendingPageNum] = useState(0);
  const [pendingPage, setPendingPage] = useState(null);
  const [reviewComments, setReviewComments] = useState({});

  // Apply leave form
  const [leaveType, setLeaveType] = useState('ANNUAL');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [reason, setReason] = useState('');

  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function loadAttendance() {
    const history = await attendanceLeaveApi.getMyAttendance({
      from: fromDate || undefined,
      to: toDate || undefined,
    });
    setAttendanceHistory(history);

    if (canSeeTeamOrReview) {
      try {
        const team = await attendanceLeaveApi.getTeamAttendance({ date: teamDate || undefined });
        setTeamAttendance(team || []);
        setTeamForbidden(false);
      } catch (err) {
        if (err.status === 403) {
          setTeamForbidden(true);
        }
      }
    }
  }

  async function loadLeaves(targetLeavePage = leavePageNum, targetPendingPage = pendingPageNum) {
    const [balRes, myRes] = await Promise.all([
      attendanceLeaveApi.getLeaveBalances({ year: leaveYear }),
      attendanceLeaveApi.getMyLeaves({
        year: leaveYear || undefined,
        status: leaveStatusFilter || undefined,
        page: targetLeavePage,
        size: 8,
      }),
    ]);
    setBalances(balRes || []);
    setMyLeavesPage(myRes);

    try {
      const pendingRes = await attendanceLeaveApi.getPendingApprovals({
        page: targetPendingPage,
        size: 8,
      });
      setPendingPage(pendingRes);
    } catch {
      setPendingPage(null);
    }
  }

  async function loadAll() {
    setError('');
    try {
      await Promise.all([loadAttendance(), loadLeaves()]);
    } catch (err) {
      setError(err.message);
    }
  }

  useEffect(() => {
    loadAll();
  }, [fromDate, toDate, teamDate, leaveYear, leaveStatusFilter, leavePageNum, pendingPageNum]);

  async function handleClockIn() {
    setError('');
    setNotice('');
    try {
      await attendanceLeaveApi.clockIn({ workMode });
      setNotice(`Clocked in (${workMode}).`);
      await loadAttendance();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleClockOut() {
    setError('');
    setNotice('');
    try {
      await attendanceLeaveApi.clockOut({});
      setNotice('Clocked out successfully.');
      await loadAttendance();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleApplyLeave(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await attendanceLeaveApi.applyLeave({ leaveType, startDate, endDate, reason });
      setReason('');
      setNotice('Leave request submitted.');
      setLeavePageNum(0);
      await loadLeaves(0, pendingPageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleReviewLeave(id, decision) {
    setError('');
    setNotice('');
    try {
      await attendanceLeaveApi.reviewLeave(id, {
        decision,
        reviewerComment: reviewComments[id] || undefined,
      });
      setNotice(`Leave request ${decision.toLowerCase()}.`);
      await loadLeaves(leavePageNum, pendingPageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleCancelLeave(id) {
    setError('');
    setNotice('');
    try {
      await attendanceLeaveApi.cancelLeave(id);
      setNotice('Leave request cancelled.');
      await loadLeaves(leavePageNum, pendingPageNum);
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="stack">
      {error && <div className="alert-error">{error}</div>}
      {notice && <div className="alert-success">{notice}</div>}

      <div className="grid-2">
        <section className="card stack">
          <div className="space-between">
            <h3 style={{ margin: 0 }}>Today's Attendance</h3>
            <Clock size={18} />
          </div>
          <div className="row" style={{ flexWrap: 'wrap' }}>
            <select
              className="select"
              style={{ width: 'auto' }}
              value={workMode}
              onChange={(e) => setWorkMode(e.target.value)}
            >
              <option value="OFFICE">Office</option>
              <option value="HYBRID">Hybrid</option>
              <option value="REMOTE">Remote</option>
            </select>
            <button type="button" className="btn btn-primary" onClick={handleClockIn}>
              Clock In
            </button>
            <button type="button" className="btn btn-secondary" onClick={handleClockOut}>
              <LogOut size={15} /> Clock Out
            </button>
          </div>

          <div className="row" style={{ flexWrap: 'wrap' }}>
            <label className="muted" style={{ fontSize: '0.84rem' }}>From:</label>
            <input
              type="date"
              className="input"
              style={{ width: 'auto' }}
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
            />
            <label className="muted" style={{ fontSize: '0.84rem' }}>To:</label>
            <input
              type="date"
              className="input"
              style={{ width: 'auto' }}
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
            />
          </div>

          {attendanceHistory && (
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <span className="badge badge-primary">Days: {attendanceHistory.totalDays}</span>
              <span className="badge badge-success">Present: {attendanceHistory.presentDays}</span>
              <span className="badge badge-warning">Late: {attendanceHistory.lateDays}</span>
              <span className="badge">Half: {attendanceHistory.halfDays}</span>
              <span className="badge">Total: {formatMinutes(attendanceHistory.totalMinutes)}</span>
            </div>
          )}

          <div className="stack" style={{ gap: '6px', maxHeight: '260px', overflowY: 'auto' }}>
            {(attendanceHistory?.logs || []).length === 0 ? (
              <div className="muted">No attendance records in this date range.</div>
            ) : (
              attendanceHistory.logs.map((log) => (
                <div key={log.id} className="subcard space-between">
                  <div>
                    <strong>{log.workDate}</strong> · {log.workMode}
                    <div className="muted" style={{ fontSize: '0.8rem' }}>
                      In: {formatDateTime(log.clockInAt)} | Out: {formatDateTime(log.clockOutAt)}
                    </div>
                  </div>
                  <div className="row">
                    <span className="muted" style={{ fontSize: '0.82rem' }}>
                      {formatMinutes(log.totalMinutes)}
                    </span>
                    <span className={`badge ${statusBadgeClass(log.status)}`}>{log.status}</span>
                  </div>
                </div>
              ))
            )}
          </div>
        </section>

        <section className="card stack">
          <div className="space-between">
            <h3 style={{ margin: 0 }}>Leave Balances & Request</h3>
            <select
              className="select select-sm"
              style={{ width: 'auto' }}
              value={leaveYear}
              onChange={(e) => {
                setLeavePageNum(0);
                setLeaveYear(Number(e.target.value));
              }}
            >
              {[currentYear - 1, currentYear, currentYear + 1].map((yr) => (
                <option key={yr} value={yr}>{yr}</option>
              ))}
            </select>
          </div>

          <div className="row" style={{ flexWrap: 'wrap' }}>
            {balances.map((b) => (
              <div key={b.id} className="badge badge-primary">
                {b.leaveType}: {b.remainingDays}/{b.allocatedDays} left (used {b.usedDays}, pending {b.pendingDays})
              </div>
            ))}
          </div>

          <form onSubmit={handleApplyLeave} className="stack">
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <select
                className="select"
                style={{ width: 'auto' }}
                value={leaveType}
                onChange={(e) => setLeaveType(e.target.value)}
              >
                <option value="ANNUAL">Annual</option>
                <option value="SICK">Sick</option>
                <option value="CASUAL">Casual</option>
                <option value="UNPAID">Unpaid</option>
              </select>
              <input
                type="date"
                className="input"
                style={{ width: 'auto' }}
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                required
              />
              <input
                type="date"
                className="input"
                style={{ width: 'auto' }}
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                required
              />
            </div>
            <input
              className="input"
              placeholder="Reason for leave..."
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              required
            />
            <button type="submit" className="btn btn-primary">
              <Calendar size={15} /> Apply for Leave
            </button>
          </form>
        </section>
      </div>

      <section className="card stack">
        <div className="space-between" style={{ flexWrap: 'wrap', gap: '8px' }}>
          <h3 style={{ margin: 0 }}>My Leave Requests</h3>
          <select
            className="select"
            style={{ width: 'auto' }}
            value={leaveStatusFilter}
            onChange={(e) => {
              setLeavePageNum(0);
              setLeaveStatusFilter(e.target.value);
            }}
          >
            <option value="">All Statuses</option>
            <option value="PENDING">PENDING</option>
            <option value="APPROVED">APPROVED</option>
            <option value="REJECTED">REJECTED</option>
            <option value="CANCELLED">CANCELLED</option>
          </select>
        </div>

        {(myLeavesPage?.content || []).length === 0 ? (
          <div className="muted">No leave requests found.</div>
        ) : (
          myLeavesPage.content.map((lr) => (
            <div key={lr.id} className="subcard space-between" style={{ flexWrap: 'wrap', gap: '8px' }}>
              <div>
                <strong>{lr.leaveType}</strong> ({lr.startDate} to {lr.endDate} · {lr.totalDays} days)
                <div className="muted" style={{ fontSize: '0.84rem' }}>{lr.reason}</div>
                {lr.reviewerComment && (
                  <div className="muted" style={{ fontSize: '0.8rem' }}>
                    Reviewer note ({lr.approverName}): {lr.reviewerComment}
                  </div>
                )}
              </div>
              <div className="row">
                <span className={`badge ${statusBadgeClass(lr.status)}`}>{lr.status}</span>
                {lr.status === 'PENDING' && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => handleCancelLeave(lr.id)}
                  >
                    Cancel
                  </button>
                )}
              </div>
            </div>
          ))
        )}
        <Pagination pageData={myLeavesPage} onPageChange={setLeavePageNum} />
      </section>

      {pendingPage && (
        <section className="card stack">
          <h3 style={{ margin: 0 }}>Pending Leave Approvals</h3>
          {pendingPage.content.length === 0 ? (
            <div className="muted">No pending leave approvals in your queue.</div>
          ) : (
            pendingPage.content.map((lr) => (
              <div key={lr.id} className="subcard stack" style={{ gap: '8px' }}>
                <div className="space-between" style={{ flexWrap: 'wrap' }}>
                  <div>
                    <strong>{lr.employeeName}</strong> ({lr.employeeCode}) — {lr.leaveType} ({lr.totalDays} days)
                    <div className="muted" style={{ fontSize: '0.84rem' }}>
                      {lr.startDate} to {lr.endDate} · {lr.reason}
                    </div>
                  </div>
                  <span className="badge badge-warning">{lr.status}</span>
                </div>
                <div className="row" style={{ flexWrap: 'wrap' }}>
                  <input
                    className="input"
                    style={{ flex: '1 1 220px' }}
                    placeholder="Optional reviewer comment..."
                    value={reviewComments[lr.id] || ''}
                    onChange={(e) =>
                      setReviewComments((prev) => ({ ...prev, [lr.id]: e.target.value }))
                    }
                  />
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={() => handleReviewLeave(lr.id, 'APPROVED')}
                  >
                    <CheckCircle2 size={14} /> Approve
                  </button>
                  <button
                    type="button"
                    className="btn btn-danger btn-sm"
                    onClick={() => handleReviewLeave(lr.id, 'REJECTED')}
                  >
                    <XCircle size={14} /> Reject
                  </button>
                </div>
              </div>
            ))
          )}
          <Pagination pageData={pendingPage} onPageChange={setPendingPageNum} />
        </section>
      )}

      {canSeeTeamOrReview && !teamForbidden && (
        <section className="card stack">
          <div className="space-between" style={{ flexWrap: 'wrap', gap: '8px' }}>
            <div className="row">
              <Users size={18} />
              <h3 style={{ margin: 0 }}>Team Attendance</h3>
            </div>
            <input
              type="date"
              className="input"
              style={{ width: 'auto' }}
              value={teamDate}
              onChange={(e) => setTeamDate(e.target.value)}
            />
          </div>

          {teamAttendance.length === 0 ? (
            <div className="muted">No team clock-ins recorded for {teamDate}.</div>
          ) : (
            teamAttendance.map((row) => (
              <div key={row.id} className="subcard space-between">
                <div>
                  <strong>{row.employeeName}</strong> ({row.employeeCode}) · {row.departmentCode || '—'}
                  <div className="muted" style={{ fontSize: '0.8rem' }}>
                    {row.workMode} · In: {formatDateTime(row.clockInAt)} · Out: {formatDateTime(row.clockOutAt)}
                  </div>
                </div>
                <div className="row">
                  <span className="muted" style={{ fontSize: '0.82rem' }}>
                    {formatMinutes(row.totalMinutes)}
                  </span>
                  <span className={`badge ${statusBadgeClass(row.status)}`}>{row.status}</span>
                </div>
              </div>
            ))
          )}
        </section>
      )}
    </div>
  );
}
