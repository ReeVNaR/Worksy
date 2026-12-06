import { useEffect, useState } from 'react';
import { Building2, Search, Users } from 'lucide-react';
import { apiRequest } from '../api/client';

export default function DirectoryPage() {
  const [employees, setEmployees] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [search, setSearch] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [error, setError] = useState('');

  async function loadDirectory(searchTerm = search, dept = departmentId) {
    try {
      const params = new URLSearchParams();
      if (searchTerm.trim()) params.set('search', searchTerm.trim());
      if (dept) params.set('departmentId', dept);

      const [empPage, deptPage] = await Promise.all([
        apiRequest(`/api/v1/employees?${params.toString()}`),
        apiRequest('/api/v1/departments?size=50'),
      ]);
      setEmployees(empPage?.content || []);
      setDepartments(deptPage?.content || []);
    } catch (err) {
      setError(err.message);
    }
  }

  useEffect(() => {
    loadDirectory('', '');
  }, []);

  function handleFilter(e) {
    e.preventDefault();
    loadDirectory(search, departmentId);
  }

  return (
    <div className="stack">
      {error && <div className="alert-error">{error}</div>}

      <div className="grid-3">
        {departments.map((d) => (
          <div key={d.id} className="card stack" style={{ gap: 6 }}>
            <div className="space-between">
              <strong className="row"><Building2 size={15} color="#4f46e5" /> {d.name}</strong>
              <span className="badge badge-primary">{d.code}</span>
            </div>
            <div className="muted">{d.description || 'Department'}</div>
            <div className="muted" style={{ fontSize: '0.8rem' }}>
              {d.employeeCount} member{d.employeeCount === 1 ? '' : 's'}
            </div>
          </div>
        ))}
      </div>

      <form onSubmit={handleFilter} className="card row">
        <div className="row" style={{ flex: 1 }}>
          <Search size={16} color="#64748b" />
          <input
            className="input"
            style={{ flex: 1 }}
            placeholder="Search by name, email, or employee code..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
        <select
          className="select"
          style={{ width: 200 }}
          value={departmentId}
          onChange={(e) => {
            setDepartmentId(e.target.value);
            loadDirectory(search, e.target.value);
          }}
        >
          <option value="">All Departments</option>
          {departments.map((d) => (
            <option key={d.id} value={d.id}>{d.name}</option>
          ))}
        </select>
        <button type="submit" className="btn btn-primary">Search</button>
      </form>

      <div className="card stack">
        <div className="row">
          <Users size={16} color="#4f46e5" />
          <strong>Employees ({employees.length})</strong>
        </div>
        <div className="grid-2">
          {employees.map((emp) => (
            <div
              key={emp.id}
              style={{ border: '1px solid var(--border)', borderRadius: 10, padding: '12px 14px' }}
              className="stack"
            >
              <div className="space-between">
                <strong>{emp.firstName} {emp.lastName}</strong>
                <span className={`badge ${emp.status === 'ACTIVE' ? 'badge-success' : 'badge-warning'}`}>
                  {emp.status}
                </span>
              </div>
              <div className="muted">{emp.jobTitle || 'Team Member'} · {emp.department?.name}</div>
              <div className="muted" style={{ fontSize: '0.82rem' }}>
                {emp.email} · {emp.employeeCode} · <span className="badge">{emp.role?.name}</span>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
