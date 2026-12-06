import { useEffect, useState } from 'react';
import { Clock, Heart, MessageSquare, Pin, Send } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function FeedPage() {
  const { user } = useAuth();
  const canAnnounce = user?.role?.name === 'ADMIN' || user?.role?.name === 'HR_MANAGER';

  const [posts, setPosts] = useState([]);
  const [filterType, setFilterType] = useState('');
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const [postType, setPostType] = useState('UPDATE');
  const [pinned, setPinned] = useState(false);
  const [error, setError] = useState('');

  const [todayLog, setTodayLog] = useState(null);
  const [workMode, setWorkMode] = useState('OFFICE');
  const [attendanceMsg, setAttendanceMsg] = useState('');

  const [openComments, setOpenComments] = useState({});
  const [commentsByPost, setCommentsByPost] = useState({});
  const [commentInputs, setCommentInputs] = useState({});

  const today = new Date().toISOString().slice(0, 10);

  async function loadFeed(selectedType = filterType) {
    const query = selectedType ? `?postType=${selectedType}` : '';
    const page = await apiRequest(`/api/v1/posts${query}`);
    setPosts(page?.content || []);
  }

  async function loadTodayAttendance() {
    try {
      const history = await apiRequest(`/api/v1/attendance/me?from=${today}&to=${today}`);
      setTodayLog(history?.logs?.[0] || null);
    } catch {
      setTodayLog(null);
    }
  }

  useEffect(() => {
    loadFeed().catch((err) => setError(err.message));
    loadTodayAttendance();
  }, []);

  async function handleClockIn() {
    setError('');
    setAttendanceMsg('');
    try {
      const log = await apiRequest('/api/v1/attendance/clock-in', {
        method: 'POST',
        body: JSON.stringify({ workMode, workDate: today }),
      });
      setTodayLog(log);
      setAttendanceMsg(`Clocked in (${log.workMode})`);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleClockOut() {
    setError('');
    setAttendanceMsg('');
    try {
      const log = await apiRequest('/api/v1/attendance/clock-out', {
        method: 'POST',
        body: JSON.stringify({ workDate: today }),
      });
      setTodayLog(log);
      setAttendanceMsg(`Clocked out (${log.totalMinutes} mins logged)`);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleCreatePost(e) {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/posts', {
        method: 'POST',
        body: JSON.stringify({
          title: title.trim() || null,
          content,
          postType,
          pinned: canAnnounce ? pinned : false,
        }),
      });
      setTitle('');
      setContent('');
      setPostType('UPDATE');
      setPinned(false);
      await loadFeed(filterType);
    } catch (err) {
      setError(err.message);
    }
  }

  async function toggleReaction(post) {
    try {
      if (post.reactedByCurrentEmployee) {
        await apiRequest(`/api/v1/posts/${post.id}/reactions`, { method: 'DELETE' });
      } else {
        await apiRequest(`/api/v1/posts/${post.id}/reactions`, {
          method: 'PUT',
          body: JSON.stringify({ reactionType: 'LIKE' }),
        });
      }
      await loadFeed(filterType);
    } catch (err) {
      setError(err.message);
    }
  }

  async function toggleComments(postId) {
    const nextOpen = !openComments[postId];
    setOpenComments((prev) => ({ ...prev, [postId]: nextOpen }));
    if (nextOpen) {
      const data = await apiRequest(`/api/v1/posts/${postId}/comments?size=20`);
      setCommentsByPost((prev) => ({ ...prev, [postId]: data?.content || [] }));
    }
  }

  async function submitComment(e, postId) {
    e.preventDefault();
    const text = (commentInputs[postId] || '').trim();
    if (!text) return;
    try {
      await apiRequest(`/api/v1/posts/${postId}/comments`, {
        method: 'POST',
        body: JSON.stringify({ content: text }),
      });
      setCommentInputs((prev) => ({ ...prev, [postId]: '' }));
      const data = await apiRequest(`/api/v1/posts/${postId}/comments?size=20`);
      setCommentsByPost((prev) => ({ ...prev, [postId]: data?.content || [] }));
      await loadFeed(filterType);
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="stack">
      {error && <div className="alert-error">{error}</div>}
      {attendanceMsg && <div className="alert-success">{attendanceMsg}</div>}

      <div className="card space-between">
        <div className="row">
          <Clock size={18} color="#4f46e5" />
          <div>
            <strong>Today&apos;s Attendance ({today})</strong>
            <div className="muted">
              {!todayLog
                ? 'Not clocked in yet'
                : todayLog.clockOutAt
                  ? `Completed (${todayLog.status} · ${todayLog.totalMinutes} mins)`
                  : `Clocked in (${todayLog.workMode} · ${todayLog.status})`}
            </div>
          </div>
        </div>

        <div className="row">
          {!todayLog && (
            <>
              <select
                className="select"
                style={{ width: 120 }}
                value={workMode}
                onChange={(e) => setWorkMode(e.target.value)}
              >
                <option value="OFFICE">OFFICE</option>
                <option value="REMOTE">REMOTE</option>
                <option value="HYBRID">HYBRID</option>
              </select>
              <button type="button" className="btn btn-primary" onClick={handleClockIn}>
                Clock In
              </button>
            </>
          )}
          {todayLog && !todayLog.clockOutAt && (
            <button type="button" className="btn btn-secondary" onClick={handleClockOut}>
              Clock Out
            </button>
          )}
          {todayLog && todayLog.clockOutAt && (
            <span className="badge badge-success">Done for today</span>
          )}
        </div>
      </div>

      <form onSubmit={handleCreatePost} className="card stack">
        <div className="space-between">
          <strong>Share an update</strong>
          <div className="row">
            <select
              className="select"
              style={{ width: 160 }}
              value={postType}
              onChange={(e) => setPostType(e.target.value)}
            >
              <option value="UPDATE">Update</option>
              <option value="RECOGNITION">Recognition</option>
              <option value="POLL">Poll</option>
              {canAnnounce && <option value="ANNOUNCEMENT">Announcement</option>}
            </select>
            {canAnnounce && (
              <label className="row muted" style={{ fontSize: '0.85rem' }}>
                <input
                  type="checkbox"
                  checked={pinned}
                  onChange={(e) => setPinned(e.target.checked)}
                />
                Pin
              </label>
            )}
          </div>
        </div>
        <input
          className="input"
          placeholder="Optional title"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
        />
        <textarea
          className="textarea"
          rows={3}
          placeholder={`What's happening, ${user?.firstName || ''}?`}
          value={content}
          onChange={(e) => setContent(e.target.value)}
          required
        />
        <div className="space-between">
          <span className="muted">Posting as {user?.firstName} {user?.lastName}</span>
          <button type="submit" className="btn btn-primary">
            <Send size={15} />
            Publish
          </button>
        </div>
      </form>

      <div className="row">
        {['', 'ANNOUNCEMENT', 'UPDATE'].map((type) => (
          <button
            key={type || 'ALL'}
            type="button"
            className={`btn ${filterType === type ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => {
              setFilterType(type);
              loadFeed(type);
            }}
          >
            {type === '' ? 'All Posts' : type === 'ANNOUNCEMENT' ? 'Announcements' : 'Updates'}
          </button>
        ))}
      </div>

      {posts.length === 0 ? (
        <div className="card muted">No posts found yet.</div>
      ) : (
        posts.map((post) => (
          <div key={post.id} className="card stack">
            <div className="space-between">
              <div>
                <strong>{post.author?.fullName}</strong>
                <div className="muted">
                  {post.author?.jobTitle || 'Employee'} · {new Date(post.createdAt).toLocaleString()}
                </div>
              </div>
              <div className="row">
                {post.pinned && (
                  <span className="badge badge-warning">
                    <Pin size={12} /> Pinned
                  </span>
                )}
                <span className={`badge ${post.postType === 'ANNOUNCEMENT' ? 'badge-primary' : ''}`}>
                  {post.postType}
                </span>
              </div>
            </div>

            {post.title && <h3 style={{ margin: '2px 0', fontSize: '1.05rem' }}>{post.title}</h3>}
            <p style={{ margin: 0, whiteSpace: 'pre-wrap' }}>{post.content}</p>

            <div className="row" style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }}>
              <button
                type="button"
                className={`btn ${post.reactedByCurrentEmployee ? 'btn-primary' : 'btn-secondary'}`}
                onClick={() => toggleReaction(post)}
              >
                <Heart size={15} />
                {post.reactionCount || 0}
              </button>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => toggleComments(post.id)}
              >
                <MessageSquare size={15} />
                {post.commentCount || 0} Comments
              </button>
            </div>

            {openComments[post.id] && (
              <div className="stack" style={{ paddingTop: 8, borderTop: '1px dashed var(--border)' }}>
                {(commentsByPost[post.id] || []).map((c) => (
                  <div key={c.id} style={{ background: '#f8fafc', padding: '8px 12px', borderRadius: 8 }}>
                    <div className="space-between">
                      <strong style={{ fontSize: '0.86rem' }}>{c.author?.fullName}</strong>
                      <span className="muted" style={{ fontSize: '0.76rem' }}>
                        {new Date(c.createdAt).toLocaleString()}
                      </span>
                    </div>
                    <div style={{ fontSize: '0.9rem' }}>{c.content}</div>
                  </div>
                ))}
                <form onSubmit={(e) => submitComment(e, post.id)} className="row">
                  <input
                    className="input"
                    style={{ flex: 1 }}
                    placeholder="Write a comment..."
                    value={commentInputs[post.id] || ''}
                    onChange={(e) => setCommentInputs((prev) => ({ ...prev, [post.id]: e.target.value }))}
                  />
                  <button type="submit" className="btn btn-primary">Reply</button>
                </form>
              </div>
            )}
          </div>
        ))
      )}
    </div>
  );
}
