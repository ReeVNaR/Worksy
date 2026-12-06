import { useState } from 'react';
import { Briefcase, Home, LogOut, Users } from 'lucide-react';
import NotificationsBell from './components/NotificationsBell';
import { AuthProvider, useAuth } from './context/AuthContext';
import DirectoryPage from './pages/DirectoryPage';
import FeedPage from './pages/FeedPage';
import LoginPage from './pages/LoginPage';
import WorkspacePage from './pages/WorkspacePage';

const NAV_ITEMS = [
  { id: 'feed', label: 'Social Feed', icon: Home },
  { id: 'directory', label: 'Directory', icon: Users },
  { id: 'workspace', label: 'Work Hub', icon: Briefcase },
];

function Shell() {
  const { user, loading, logout } = useAuth();
  const [activePage, setActivePage] = useState('feed');

  if (loading) {
    return (
      <div className="login-wrapper">
        <div className="card">Loading Worksy...</div>
      </div>
    );
  }

  if (!user) {
    return <LoginPage />;
  }

  const currentItem = NAV_ITEMS.find((item) => item.id === activePage) || NAV_ITEMS[0];

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">W</div>
          <span>Worksy</span>
        </div>

        <nav className="nav-list">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-btn ${activePage === item.id ? 'active' : ''}`}
                onClick={() => setActivePage(item.id)}
              >
                <Icon size={17} />
                {item.label}
              </button>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <div style={{ fontWeight: 600, color: '#fff' }}>{user.firstName} {user.lastName}</div>
          <div style={{ color: '#94a3b8', fontSize: '0.78rem' }}>{user.role?.name} · {user.department?.code}</div>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <h2 className="topbar-title">{currentItem.label}</h2>
          <div className="topbar-actions">
            <span className="badge badge-primary">{user.role?.name}</span>
            <NotificationsBell />
            <button type="button" className="btn btn-secondary" onClick={logout}>
              <LogOut size={15} />
              Logout
            </button>
          </div>
        </header>

        <main className="content">
          {activePage === 'feed' && <FeedPage />}
          {activePage === 'directory' && <DirectoryPage />}
          {activePage === 'workspace' && <WorkspacePage />}
        </main>
      </div>
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <Shell />
    </AuthProvider>
  );
}
