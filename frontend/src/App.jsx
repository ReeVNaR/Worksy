import { useState } from 'react';
import {
  CalendarCheck,
  ClipboardList,
  LifeBuoy,
  LogOut,
  MessageSquare,
  Newspaper,
  UserCircle,
  Users,
} from 'lucide-react';
import NotificationsBell from './components/NotificationsBell';
import { useAuth } from './context/AuthContext';
import AttendanceLeavePage from './pages/AttendanceLeavePage';
import DirectoryPage from './pages/DirectoryPage';
import FeedPage from './pages/FeedPage';
import HrRequestsPage from './pages/HrRequestsPage';
import LoginPage from './pages/LoginPage';
import MessagingPage from './pages/MessagingPage';
import ProfilePage from './pages/ProfilePage';
import TicketingPage from './pages/TicketingPage';

const NAV_ITEMS = [
  { id: 'feed', label: 'Social Feed', icon: Newspaper },
  { id: 'directory', label: 'Directory', icon: Users },
  { id: 'attendance', label: 'Attendance & Leave', icon: CalendarCheck },
  { id: 'tickets', label: 'Helpdesk Tickets', icon: LifeBuoy },
  { id: 'hr', label: 'HR Requests', icon: ClipboardList },
  { id: 'messages', label: 'Messages', icon: MessageSquare },
  { id: 'profile', label: 'My Profile', icon: UserCircle },
];

export default function App() {
  const { user, loading, logout } = useAuth();
  const [page, setPage] = useState('feed');

  if (loading) {
    return (
      <div className="login-wrapper">
        <div className="card">Loading Worksy workspace...</div>
      </div>
    );
  }

  if (!user) {
    return <LoginPage />;
  }

  const activeNav = NAV_ITEMS.find((item) => item.id === page) || NAV_ITEMS[0];

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">W</div>
          <span>Worksy</span>
        </div>

        <nav className="nav-list" aria-label="Main Navigation">
          {NAV_ITEMS.map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              type="button"
              className={`nav-btn ${page === id ? 'active' : ''}`}
              onClick={() => setPage(id)}
            >
              <Icon size={17} />
              <span>{label}</span>
            </button>
          ))}
        </nav>

        <div className="sidebar-footer stack" style={{ gap: '6px' }}>
          <div style={{ fontWeight: 600, color: '#fff' }}>
            {user.firstName} {user.lastName}
          </div>
          <div style={{ color: '#94a3b8' }}>{user.jobTitle}</div>
          <div style={{ color: '#94a3b8', fontSize: '0.78rem' }}>
            {user.department?.code} · {user.role?.name}
          </div>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <h1 className="topbar-title">{activeNav.label}</h1>
          <div className="topbar-actions">
            <NotificationsBell />
            <button type="button" className="btn btn-secondary" onClick={logout}>
              <LogOut size={15} />
              Logout
            </button>
          </div>
        </header>

        <main className="content">
          {page === 'feed' && <FeedPage />}
          {page === 'directory' && <DirectoryPage />}
          {page === 'attendance' && <AttendanceLeavePage />}
          {page === 'tickets' && <TicketingPage />}
          {page === 'hr' && <HrRequestsPage />}
          {page === 'messages' && <MessagingPage />}
          {page === 'profile' && <ProfilePage />}
        </main>
      </div>
    </div>
  );
}
