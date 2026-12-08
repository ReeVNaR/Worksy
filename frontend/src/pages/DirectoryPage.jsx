import { useEffect, useState } from 'react';
import { Building2, Edit3, KeyRound, Plus, Search, UserCheck } from 'lucide-react';
import { authApi } from '../api/authApi';
import { orgApi } from '../api/orgApi';
import Modal from '../components/Modal';
import Pagination from '../components/Pagination';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, hasAnyRole, statusBadgeClass } from '../utils/formatters';

const STATUSES = ['ACTIVE', 'ON_LEAVE', 'INACTIVE', 'TERMINATED'];

const emptyForm = {
  employeeCode: '',
  firstName: '',
  lastName: '',
  email: '',
  jobTitle: '',
  phone: '',
  status: 'ACTIVE',
  hireDate: '',
  departmentId: '',
  roleId: '',
  managerId: '',
  initialPassword: '',
};

export default function DirectoryPage() {
  const { user } = useAuth();
  const canManage = hasAnyRole(user, ['ADMIN', 'HR_MANAGER']);

  const [departments, setDepartments] = useState([]);
  const [roles, setRoles] = useState([]);
  const [empPage, setEmpPage] = useState(null);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  // Detail & Admin Modals
  const [selectedDepartment, setSelectedDepartment] = useState(null);
  const [selectedEmployee, setSelectedEmployee] = useState(null);
  const [editorMode, setEditorMode] = useState(null); // null | 'create' | 'edit'
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(emptyForm);
  const [passwordModalEmp, setPasswordModalEmp] = useState(null);
  const [newAdminPassword, setNewAdminPassword] = useState('');

  useEffect(() => {
    Promise.all([
      orgApi.getDepartments({ size: 50 }),
      orgApi.getRoles(),
    ])
      .then(([deptRes, rolesRes]) => {
        setDepartments(deptRes?.content || []);
        setRoles(rolesRes || []);
      })
      .catch((err) => setError(err.message));
  }, []);

  async function loadEmployees(targetPage = page) {
    setError('');
    try {
      const data = await orgApi.getEmployees({
        page: targetPage,
        size: 12,
        search: search || undefined,
        departmentId: departmentFilter || undefined,
        status: statusFilter || undefined,
      });
      setEmpPage(data);
    } catch (err) {
      setError(err.message);
    }
  }

  useEffect(() => {
    loadEmployees(page);
  }, [page, departmentFilter, statusFilter]);

  async function openDepartmentDetail(id) {
    try {
      const detail = await orgApi.getDepartment(id);
      setSelectedDepartment(detail);
    } catch (err) {
      setError(err.message);
    }
  }

  async function openEmployeeDetail(id) {
    try {
      const detail = await orgApi.getEmployee(id);
      setSelectedEmployee(detail);
    } catch (err) {
      setError(err.message);
    }
  }

  function openCreateModal() {
    setForm({
      ...emptyForm,
      departmentId: departments[0]?.id ? String(departments[0].id) : '',
      roleId: roles.find((r) => r.name === 'EMPLOYEE')?.id
        ? String(roles.find((r) => r.name === 'EMPLOYEE').id)
        : roles[0]?.id
          ? String(roles[0].id)
          : '',
      hireDate: new Date().toISOString().slice(0, 10),
    });
    setEditingId(null);
    setEditorMode('create');
  }

  function openEditModal(emp) {
    setForm({
      employeeCode: emp.employeeCode || '',
      firstName: emp.firstName || '',
      lastName: emp.lastName || '',
      email: emp.email || '',
      jobTitle: emp.jobTitle || '',
      phone: emp.phone || '',
      status: emp.status || 'ACTIVE',
      hireDate: emp.hireDate || '',
      departmentId: emp.department?.id ? String(emp.department.id) : '',
      roleId: emp.role?.id ? String(emp.role.id) : '',
      managerId: emp.manager?.id ? String(emp.manager.id) : '',
      initialPassword: '',
    });
    setEditingId(emp.id);
    setEditorMode('edit');
  }

  async function handleSaveEmployee(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      const payload = {
        employeeCode: form.employeeCode,
        firstName: form.firstName,
        lastName: form.lastName,
        email: form.email,
        jobTitle: form.jobTitle,
        phone: form.phone || null,
        status: form.status,
        hireDate: form.hireDate,
        departmentId: Number(form.departmentId),
        roleId: Number(form.roleId),
        managerId: form.managerId ? Number(form.managerId) : null,
      };
      if (editorMode === 'create') {
        await orgApi.createEmployee({
          ...payload,
          initialPassword: form.initialPassword || undefined,
        });
        setNotice(`Employee ${form.firstName} ${form.lastName} created.`);
      } else {
        await orgApi.updateEmployee(editingId, payload);
        setNotice(`Employee ${form.firstName} ${form.lastName} updated.`);
      }
      setEditorMode(null);
      await loadEmployees(page);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleStatusChange(empId, nextStatus) {
    setError('');
    setNotice('');
    try {
      await orgApi.updateEmployeeStatus(empId, nextStatus);
      setNotice(`Employee status updated to ${nextStatus}.`);
      await loadEmployees(page);
      if (selectedEmployee?.id === empId) {
        await openEmployeeDetail(empId);
      }
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleResetPassword(e) {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await authApi.adminResetPassword(passwordModalEmp.id, newAdminPassword);
      setNotice(`Password reset for ${passwordModalEmp.firstName} ${passwordModalEmp.lastName}.`);
      setPasswordModalEmp(null);
      setNewAdminPassword('');
    } catch (err) {
      setError(err.message);
    }
  }

  const employees = empPage?.content || [];

  return (
    <div className="stack">
      {error && <div className="alert-error">{error}</div>}
      {notice && <div className="alert-success">{notice}</div>}

      <div className="card stack">
        <div className="space-between">
          <h3 style={{ margin: 0 }}>Departments</h3>
          <span className="muted" style={{ fontSize: '0.84rem' }}>Click any department to inspect details</span>
        </div>
        <div className="row" style={{ flexWrap: 'wrap' }}>
          {departments.map((d) => (
            <div key={d.id} className="dept-chip row" style={{ gap: '6px' }}>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                onClick={() => openDepartmentDetail(d.id)}
              >
                <Building2 size={14} /> {d.name} ({d.employeeCount})
              </button>
              <button
                type="button"
                className={`btn btn-sm ${departmentFilter === String(d.id) ? 'btn-primary' : 'btn-secondary'}`}
                onClick={() => {
                  setPage(0);
                  setDepartmentFilter((prev) => (prev === String(d.id) ? '' : String(d.id)));
                }}
              >
                Filter
              </button>
            </div>
          ))}
        </div>
      </div>

      <div className="card stack">
        <div className="space-between" style={{ flexWrap: 'wrap', gap: '10px' }}>
          <form
            className="row"
            style={{ flexWrap: 'wrap', flex: '1 1 320px' }}
            onSubmit={(e) => {
              e.preventDefault();
              setPage(0);
              loadEmployees(0);
            }}
          >
            <input
              className="input"
              style={{ flex: '1 1 200px' }}
              placeholder="Search name, email, code, or title..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
            <select
              className="select"
              style={{ width: 'auto' }}
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value);
              }}
            >
              <option value="">All Statuses</option>
              {STATUSES.map((s) => (
                <option key={s} value={s}>{s}</option>
              ))}
            </select>
            <button type="submit" className="btn btn-primary">
              <Search size={15} /> Search
            </button>
          </form>

          {canManage && (
            <button type="button" className="btn btn-primary" onClick={openCreateModal}>
              <Plus size={15} /> Add Employee
            </button>
          )}
        </div>
      </div>

      <div className="grid-2">
        {employees.map((emp) => (
          <div key={emp.id} className="card stack">
            <div className="space-between" style={{ alignItems: 'flex-start' }}>
              <div>
                <button
                  type="button"
                  className="btn-link"
                  onClick={() => openEmployeeDetail(emp.id)}
                >
                  <strong>{emp.firstName} {emp.lastName}</strong>
                </button>
                <div className="muted" style={{ fontSize: '0.86rem' }}>{emp.jobTitle}</div>
              </div>
              <span className={`badge ${statusBadgeClass(emp.status)}`}>{emp.status}</span>
            </div>

            <div className="muted" style={{ fontSize: '0.84rem' }}>
              {emp.email} · {emp.employeeCode}
            </div>

            <div className="space-between" style={{ flexWrap: 'wrap', gap: '6px' }}>
              <div className="row">
                {emp.department && <span className="badge badge-primary">{emp.department.name}</span>}
                {emp.role && <span className="badge">{emp.role.name}</span>}
              </div>

              {canManage && (
                <div className="row" style={{ gap: '4px' }}>
                  <select
                    className="select select-sm"
                    aria-label={`Status for ${emp.firstName}`}
                    value={emp.status}
                    onChange={(e) => handleStatusChange(emp.id, e.target.value)}
                  >
                    {STATUSES.map((s) => (
                      <option key={s} value={s}>{s}</option>
                    ))}
                  </select>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    title="Edit employee"
                    onClick={() => openEditModal(emp)}
                  >
                    <Edit3 size={13} />
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    title="Reset password"
                    onClick={() => setPasswordModalEmp(emp)}
                  >
                    <KeyRound size={13} />
                  </button>
                </div>
              )}
            </div>
          </div>
        ))}
      </div>

      <Pagination pageData={empPage} onPageChange={setPage} />

      {selectedDepartment && (
        <Modal title={`Department: ${selectedDepartment.name}`} onClose={() => setSelectedDepartment(null)}>
          <div className="stack" style={{ fontSize: '0.92rem' }}>
            <div><strong>Code:</strong> {selectedDepartment.code}</div>
            <div><strong>Employees:</strong> {selectedDepartment.employeeCount}</div>
            <div><strong>Manager:</strong> {selectedDepartment.manager?.fullName || 'Unassigned'}</div>
            <div><strong>Description:</strong> {selectedDepartment.description || '—'}</div>
          </div>
        </Modal>
      )}

      {selectedEmployee && (
        <Modal
          title={`${selectedEmployee.firstName} ${selectedEmployee.lastName}`}
          onClose={() => setSelectedEmployee(null)}
        >
          <div className="stack" style={{ fontSize: '0.92rem' }}>
            <div className="row">
              <span className="badge">{selectedEmployee.employeeCode}</span>
              <span className={`badge ${statusBadgeClass(selectedEmployee.status)}`}>
                {selectedEmployee.status}
              </span>
              <span className="badge badge-primary">{selectedEmployee.role?.name}</span>
            </div>
            <div><strong>Email:</strong> {selectedEmployee.email}</div>
            <div><strong>Job Title:</strong> {selectedEmployee.jobTitle}</div>
            <div><strong>Phone:</strong> {selectedEmployee.phone || '—'}</div>
            <div><strong>Department:</strong> {selectedEmployee.department?.name || '—'}</div>
            <div><strong>Manager:</strong> {selectedEmployee.manager?.fullName || 'None'}</div>
            <div><strong>Hire Date:</strong> {selectedEmployee.hireDate}</div>
            <div><strong>Updated:</strong> {formatDateTime(selectedEmployee.updatedAt)}</div>
          </div>
        </Modal>
      )}

      {editorMode && (
        <Modal
          title={editorMode === 'create' ? 'Create Employee' : 'Edit Employee'}
          onClose={() => setEditorMode(null)}
          maxWidth="640px"
        >
          <form onSubmit={handleSaveEmployee} className="stack">
            <div className="grid-2">
              <input
                className="input"
                placeholder="Employee Code (e.g. ENG-020)"
                value={form.employeeCode}
                onChange={(e) => setForm((f) => ({ ...f, employeeCode: e.target.value }))}
                required
              />
              <input
                className="input"
                type="email"
                placeholder="Work Email"
                value={form.email}
                onChange={(e) => setForm((f) => ({ ...f, email: e.target.value }))}
                required
              />
              <input
                className="input"
                placeholder="First Name"
                value={form.firstName}
                onChange={(e) => setForm((f) => ({ ...f, firstName: e.target.value }))}
                required
              />
              <input
                className="input"
                placeholder="Last Name"
                value={form.lastName}
                onChange={(e) => setForm((f) => ({ ...f, lastName: e.target.value }))}
                required
              />
              <input
                className="input"
                placeholder="Job Title"
                value={form.jobTitle}
                onChange={(e) => setForm((f) => ({ ...f, jobTitle: e.target.value }))}
                required
              />
              <input
                className="input"
                placeholder="Phone"
                value={form.phone}
                onChange={(e) => setForm((f) => ({ ...f, phone: e.target.value }))}
              />
              <input
                className="input"
                type="date"
                value={form.hireDate}
                onChange={(e) => setForm((f) => ({ ...f, hireDate: e.target.value }))}
                required
              />
              <select
                className="select"
                value={form.status}
                onChange={(e) => setForm((f) => ({ ...f, status: e.target.value }))}
              >
                {STATUSES.map((s) => (
                  <option key={s} value={s}>{s}</option>
                ))}
              </select>
              <select
                className="select"
                value={form.departmentId}
                onChange={(e) => setForm((f) => ({ ...f, departmentId: e.target.value }))}
                required
              >
                <option value="">-- Department --</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.id}>{d.name}</option>
                ))}
              </select>
              <select
                className="select"
                value={form.roleId}
                onChange={(e) => setForm((f) => ({ ...f, roleId: e.target.value }))}
                required
              >
                <option value="">-- Role --</option>
                {roles.map((r) => (
                  <option key={r.id} value={r.id}>{r.name}</option>
                ))}
              </select>
              <select
                className="select"
                value={form.managerId}
                onChange={(e) => setForm((f) => ({ ...f, managerId: e.target.value }))}
              >
                <option value="">No Manager</option>
                {employees
                  .filter((e) => e.id !== editingId)
                  .map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.firstName} {e.lastName} ({e.employeeCode})
                    </option>
                  ))}
              </select>
              {editorMode === 'create' && (
                <input
                  className="input"
                  type="password"
                  placeholder="Initial Password (min 8 chars)"
                  value={form.initialPassword}
                  onChange={(e) => setForm((f) => ({ ...f, initialPassword: e.target.value }))}
                />
              )}
            </div>
            <div className="row" style={{ justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setEditorMode(null)}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary">
                <UserCheck size={15} /> {editorMode === 'create' ? 'Create Employee' : 'Save Employee'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {passwordModalEmp && (
        <Modal
          title={`Reset Password: ${passwordModalEmp.firstName} ${passwordModalEmp.lastName}`}
          onClose={() => setPasswordModalEmp(null)}
        >
          <form onSubmit={handleResetPassword} className="stack">
            <input
              className="input"
              type="password"
              placeholder="New password (min 8 chars, upper, lower, digit, special)"
              value={newAdminPassword}
              onChange={(e) => setNewAdminPassword(e.target.value)}
              required
            />
            <div className="row" style={{ justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setPasswordModalEmp(null)}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary">Update Password</button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
}
