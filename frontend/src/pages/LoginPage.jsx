import { useState } from 'react';
import { Activity, LogIn } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { statusBadgeClass } from '../utils/formatters';

export default function LoginPage() {
  const { login, health } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await login(email, password);
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="login-wrapper">
      <div className="card login-card stack">
        <div className="space-between">
          <div className="row">
            <div className="brand-mark" style={{ color: '#fff' }}>W</div>
            <div>
              <h1 style={{ margin: 0, fontSize: '1.35rem' }}>Worksy</h1>
              <div className="muted">Internal Social & Operations Hub</div>
            </div>
          </div>
          {health && (
            <span className={`badge ${statusBadgeClass(health.status)}`}>
              <Activity size={12} style={{ marginRight: 4 }} />
              {health.status}
            </span>
          )}
        </div>

        {error && <div className="alert-error">{error}</div>}

        <form onSubmit={handleSubmit} className="stack">
          <div>
            <label className="muted" htmlFor="login-email">Work Email</label>
            <input
              id="login-email"
              type="email"
              className="input"
              placeholder="you@worksy.local"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </div>

          <div>
            <label className="muted" htmlFor="login-password">Password</label>
            <input
              id="login-password"
              type="password"
              className="input"
              placeholder="Enter password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={submitting}>
            <LogIn size={16} />
            {submitting ? 'Signing in...' : 'Sign in'}
          </button>
        </form>

        <div className="muted" style={{ fontSize: '0.8rem', borderTop: '1px solid var(--border)', paddingTop: 10 }}>
          Running with <code>demo</code> profile? Try <code>alex@worksy.local</code>,{' '}
          <code>hr@worksy.local</code>, <code>agent@worksy.local</code>, or <code>admin@worksy.local</code>.
        </div>
      </div>
    </div>
  );
}
