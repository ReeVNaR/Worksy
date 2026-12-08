import { useEffect, useState } from 'react';
import {
  CornerDownRight,
  Edit3,
  Eye,
  MessageSquare,
  Pin,
  RefreshCw,
  Send,
  Trash2,
} from 'lucide-react';
import { feedApi } from '../api/feedApi';
import { orgApi } from '../api/orgApi';
import Modal from '../components/Modal';
import Pagination from '../components/Pagination';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, hasAnyRole } from '../utils/formatters';

const REACTIONS = [
  { type: 'LIKE', label: 'Like', emoji: '👍' },
  { type: 'CELEBRATE', label: 'Celebrate', emoji: '🎉' },
  { type: 'SUPPORT', label: 'Support', emoji: '🤝' },
  { type: 'LOVE', label: 'Love', emoji: '❤️' },
  { type: 'INSIGHTFUL', label: 'Insightful', emoji: '💡' },
];

const POST_TYPES = ['UPDATE', 'ANNOUNCEMENT', 'RECOGNITION', 'POLL'];

export default function FeedPage() {
  const { user } = useAuth();
  const isAdminOrHr = hasAnyRole(user, ['ADMIN', 'HR_MANAGER']);
  const isAdmin = hasAnyRole(user, ['ADMIN']);

  const [viewMode, setViewMode] = useState('all'); // all | announcements | me | employee
  const [filters, setFilters] = useState({
    search: '',
    postType: '',
    departmentId: '',
    employeeId: '',
    pinned: '',
  });
  const [page, setPage] = useState(0);
  const [feedData, setFeedData] = useState(null);
  const [departments, setDepartments] = useState([]);
  const [employees, setEmployees] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Composer state
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const [postType, setPostType] = useState('UPDATE');
  const [departmentId, setDepartmentId] = useState('');
  const [pinned, setPinned] = useState(false);

  // Post Edit & Detail modals
  const [editingPost, setEditingPost] = useState(null);
  const [detailPost, setDetailPost] = useState(null);
  const [reactionBreakdown, setReactionBreakdown] = useState(null);

  // Comments & nested replies state per post
  const [openCommentsPostId, setOpenCommentsPostId] = useState(null);
  const [commentsPage, setCommentsPage] = useState({});
  const [commentText, setCommentText] = useState({});
  const [repliesByComment, setRepliesByComment] = useState({});
  const [replyDraft, setReplyDraft] = useState({});
  const [activeReplyParentId, setActiveReplyParentId] = useState(null);
  const [editingComment, setEditingComment] = useState(null);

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

  async function loadFeed(targetPage = page) {
    setLoading(true);
    setError('');
    try {
      let data;
      const basePage = { page: targetPage, size: 10 };
      if (viewMode === 'announcements') {
        data = await feedApi.getAnnouncements({
          ...basePage,
          departmentId: filters.departmentId || undefined,
        });
      } else if (viewMode === 'me') {
        data = await feedApi.getMyPosts(basePage);
      } else if (viewMode === 'employee' && filters.employeeId) {
        data = await feedApi.getPostsByEmployee(filters.employeeId, basePage);
      } else {
        data = await feedApi.getPosts({
          ...basePage,
          search: filters.search || undefined,
          postType: filters.postType || undefined,
          departmentId: filters.departmentId || undefined,
          pinned: filters.pinned === '' ? undefined : filters.pinned,
        });
      }
      setFeedData(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadFeed(page);
  }, [viewMode, page, filters.postType, filters.departmentId, filters.employeeId, filters.pinned]);

  async function handleCreatePost(e) {
    e.preventDefault();
    setError('');
    try {
      await feedApi.createPost({
        title,
        content,
        postType,
        departmentId: departmentId ? Number(departmentId) : null,
        pinned: isAdminOrHr ? pinned : false,
      });
      setTitle('');
      setContent('');
      setPostType('UPDATE');
      setDepartmentId('');
      setPinned(false);
      setPage(0);
      await loadFeed(0);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleSavePostEdit(e) {
    e.preventDefault();
    try {
      await feedApi.updatePost(editingPost.id, {
        title: editingPost.title,
        content: editingPost.content,
        postType: editingPost.postType,
        departmentId: editingPost.departmentId ? Number(editingPost.departmentId) : null,
        pinned: isAdminOrHr ? Boolean(editingPost.pinned) : false,
      });
      setEditingPost(null);
      await loadFeed(page);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleDeletePost(postId) {
    try {
      await feedApi.deletePost(postId);
      await loadFeed(page);
    } catch (err) {
      setError(err.message);
    }
  }

  async function openPostDetail(postId) {
    try {
      const [fullPost, reactionSummary] = await Promise.all([
        feedApi.getPost(postId),
        feedApi.getReactions(postId),
      ]);
      setDetailPost(fullPost);
      setReactionBreakdown(reactionSummary);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleReaction(post, reactionType) {
    try {
      if (post.currentEmployeeReaction === reactionType) {
        await feedApi.removeReaction(post.id);
      } else if (!post.reactedByCurrentEmployee) {
        await feedApi.addReaction(post.id, reactionType);
      } else {
        await feedApi.upsertReaction(post.id, reactionType);
      }
      await loadFeed(page);
    } catch (err) {
      setError(err.message);
    }
  }

  async function loadComments(postId, commentPage = 0) {
    try {
      const data = await feedApi.getComments(postId, {
        topLevelOnly: true,
        page: commentPage,
        size: 10,
      });
      setCommentsPage((prev) => ({ ...prev, [postId]: data }));
    } catch (err) {
      setError(err.message);
    }
  }

  async function toggleComments(postId) {
    if (openCommentsPostId === postId) {
      setOpenCommentsPostId(null);
      return;
    }
    setOpenCommentsPostId(postId);
    await loadComments(postId, 0);
  }

  async function handleAddComment(postId, parentCommentId = null) {
    const contentValue = parentCommentId ? replyDraft[parentCommentId] : commentText[postId];
    if (!contentValue?.trim()) return;
    try {
      await feedApi.addComment(postId, {
        content: contentValue.trim(),
        parentCommentId,
      });
      if (parentCommentId) {
        setReplyDraft((prev) => ({ ...prev, [parentCommentId]: '' }));
        setActiveReplyParentId(null);
        await loadReplies(postId, parentCommentId);
      } else {
        setCommentText((prev) => ({ ...prev, [postId]: '' }));
      }
      await loadComments(postId, commentsPage[postId]?.page || 0);
      await loadFeed(page);
    } catch (err) {
      setError(err.message);
    }
  }

  async function loadReplies(postId, parentCommentId) {
    try {
      const res = await feedApi.getComments(postId, {
        parentCommentId,
        topLevelOnly: false,
        size: 20,
      });
      setRepliesByComment((prev) => ({ ...prev, [parentCommentId]: res?.content || [] }));
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleSaveCommentEdit(e) {
    e.preventDefault();
    try {
      await feedApi.updateComment(editingComment.postId, editingComment.id, editingComment.content);
      const { postId, parentCommentId } = editingComment;
      setEditingComment(null);
      await loadComments(postId, commentsPage[postId]?.page || 0);
      if (parentCommentId) {
        await loadReplies(postId, parentCommentId);
      }
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleDeleteComment(postId, commentId, parentCommentId) {
    try {
      await feedApi.deleteComment(postId, commentId);
      await loadComments(postId, commentsPage[postId]?.page || 0);
      if (parentCommentId) {
        await loadReplies(postId, parentCommentId);
      }
      await loadFeed(page);
    } catch (err) {
      setError(err.message);
    }
  }

  const posts = feedData?.content || [];

  return (
    <div className="stack">
      <div className="space-between" style={{ flexWrap: 'wrap', gap: '10px' }}>
        <div className="row" style={{ flexWrap: 'wrap' }}>
          {[
            ['all', 'All Posts'],
            ['announcements', 'Announcements'],
            ['me', 'My Posts'],
            ['employee', 'By Teammate'],
          ].map(([key, label]) => (
            <button
              key={key}
              type="button"
              className={`btn btn-sm ${viewMode === key ? 'btn-primary' : 'btn-secondary'}`}
              onClick={() => {
                setViewMode(key);
                setPage(0);
              }}
            >
              {label}
            </button>
          ))}
        </div>

        <button type="button" className="btn btn-secondary btn-sm" onClick={() => loadFeed(page)}>
          <RefreshCw size={14} /> Refresh
        </button>
      </div>

      {viewMode === 'all' && (
        <form
          className="card row"
          style={{ flexWrap: 'wrap', gap: '10px' }}
          onSubmit={(e) => {
            e.preventDefault();
            setPage(0);
            loadFeed(0);
          }}
        >
          <input
            className="input"
            style={{ flex: '1 1 200px' }}
            placeholder="Search posts..."
            value={filters.search}
            onChange={(e) => setFilters((f) => ({ ...f, search: e.target.value }))}
          />
          <select
            className="select"
            style={{ width: 'auto' }}
            value={filters.postType}
            onChange={(e) => {
              setPage(0);
              setFilters((f) => ({ ...f, postType: e.target.value }));
            }}
          >
            <option value="">All Types</option>
            {POST_TYPES.map((t) => (
              <option key={t} value={t}>{t}</option>
            ))}
          </select>
          <select
            className="select"
            style={{ width: 'auto' }}
            value={filters.departmentId}
            onChange={(e) => {
              setPage(0);
              setFilters((f) => ({ ...f, departmentId: e.target.value }));
            }}
          >
            <option value="">All Departments</option>
            {departments.map((d) => (
              <option key={d.id} value={d.id}>{d.name}</option>
            ))}
          </select>
          <select
            className="select"
            style={{ width: 'auto' }}
            value={filters.pinned}
            onChange={(e) => {
              setPage(0);
              setFilters((f) => ({ ...f, pinned: e.target.value }));
            }}
          >
            <option value="">Pinned & Normal</option>
            <option value="true">Pinned Only</option>
            <option value="false">Non-Pinned</option>
          </select>
          <button type="submit" className="btn btn-secondary btn-sm">Apply</button>
        </form>
      )}

      {viewMode === 'employee' && (
        <div className="card row">
          <label className="muted" htmlFor="feed-emp-filter">Select Teammate:</label>
          <select
            id="feed-emp-filter"
            className="select"
            style={{ maxWidth: '300px' }}
            value={filters.employeeId}
            onChange={(e) => {
              setPage(0);
              setFilters((f) => ({ ...f, employeeId: e.target.value }));
            }}
          >
            <option value="">-- Choose employee --</option>
            {employees.map((emp) => (
              <option key={emp.id} value={emp.id}>
                {emp.firstName} {emp.lastName} ({emp.employeeCode})
              </option>
            ))}
          </select>
        </div>
      )}

      <div className="card stack">
        <div className="space-between">
          <h3 style={{ margin: 0 }}>Share an update</h3>
          <span className="muted" style={{ fontSize: '0.84rem' }}>
            Posting as {user?.firstName} {user?.lastName}
          </span>
        </div>

        {error && <div className="alert-error">{error}</div>}

        <form onSubmit={handleCreatePost} className="stack">
          <input
            className="input"
            placeholder="Post title"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
          />
          <textarea
            className="textarea"
            placeholder="Share a win, announcement, recognition, or question..."
            value={content}
            onChange={(e) => setContent(e.target.value)}
            required
          />
          <div className="row" style={{ flexWrap: 'wrap', gap: '10px', justifyContent: 'space-between' }}>
            <div className="row" style={{ flexWrap: 'wrap', gap: '10px' }}>
              <select
                className="select"
                style={{ width: 'auto' }}
                value={postType}
                onChange={(e) => setPostType(e.target.value)}
              >
                <option value="UPDATE">Update</option>
                <option value="RECOGNITION">Recognition</option>
                <option value="POLL">Poll / Question</option>
                {isAdminOrHr && <option value="ANNOUNCEMENT">Announcement</option>}
              </select>

              <select
                className="select"
                style={{ width: 'auto' }}
                value={departmentId}
                onChange={(e) => setDepartmentId(e.target.value)}
              >
                <option value="">Company-wide</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.id}>{d.name}</option>
                ))}
              </select>

              {isAdminOrHr && (
                <label className="row" style={{ fontSize: '0.86rem', gap: '6px' }}>
                  <input
                    type="checkbox"
                    checked={pinned}
                    onChange={(e) => setPinned(e.target.checked)}
                  />
                  Pin post
                </label>
              )}
            </div>

            <button type="submit" className="btn btn-primary">
              <Send size={15} />
              Publish Post
            </button>
          </div>
        </form>
      </div>

      {loading ? (
        <div className="card muted">Loading feed...</div>
      ) : posts.length === 0 ? (
        <div className="card muted">No posts match this filter yet.</div>
      ) : (
        posts.map((post) => {
          const canManagePost = post.author?.id === user?.id || isAdmin;
          const postComments = commentsPage[post.id]?.content || [];

          return (
            <article key={post.id} className="card stack">
              <div className="space-between" style={{ alignItems: 'flex-start', gap: '10px' }}>
                <div>
                  <div className="row" style={{ flexWrap: 'wrap' }}>
                    {post.pinned && (
                      <span className="badge badge-warning">
                        <Pin size={11} style={{ marginRight: 3 }} /> Pinned
                      </span>
                    )}
                    <span className="badge badge-primary">{post.postType}</span>
                    {post.department && <span className="badge">{post.department.code}</span>}
                  </div>
                  <h4 style={{ margin: '6px 0 4px' }}>{post.title}</h4>
                  <div className="muted" style={{ fontSize: '0.84rem' }}>
                    {post.author?.fullName} ({post.author?.jobTitle}) · {formatDateTime(post.createdAt)}
                  </div>
                </div>

                <div className="row" style={{ gap: '4px' }}>
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    title="Inspect post & reactions"
                    onClick={() => openPostDetail(post.id)}
                  >
                    <Eye size={14} />
                  </button>
                  {canManagePost && (
                    <>
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        title="Edit post"
                        onClick={() =>
                          setEditingPost({
                            id: post.id,
                            title: post.title,
                            content: post.content,
                            postType: post.postType,
                            departmentId: post.department?.id || '',
                            pinned: post.pinned,
                          })
                        }
                      >
                        <Edit3 size={14} />
                      </button>
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        title="Delete post"
                        onClick={() => handleDeletePost(post.id)}
                      >
                        <Trash2 size={14} />
                      </button>
                    </>
                  )}
                </div>
              </div>

              <p style={{ margin: 0, whiteSpace: 'pre-wrap' }}>{post.content}</p>

              <div className="row" style={{ flexWrap: 'wrap', gap: '6px' }}>
                {REACTIONS.map((r) => {
                  const count = post.reactionCountsByType?.[r.type] || 0;
                  const active = post.currentEmployeeReaction === r.type;
                  return (
                    <button
                      key={r.type}
                      type="button"
                      className={`btn btn-sm ${active ? 'btn-primary' : 'btn-secondary'}`}
                      onClick={() => handleReaction(post, r.type)}
                    >
                      <span>{r.emoji}</span> {r.label} ({count})
                    </button>
                  );
                })}

                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => toggleComments(post.id)}
                >
                  <MessageSquare size={14} />
                  Comments ({post.commentCount})
                </button>
              </div>

              {openCommentsPostId === post.id && (
                <div className="stack" style={{ borderTop: '1px solid var(--border)', paddingTop: 12 }}>
                  {postComments.map((c) => {
                    const canManageComment = c.author?.id === user?.id || isAdmin;
                    const loadedReplies = repliesByComment[c.id];
                    return (
                      <div key={c.id} className="comment-block stack" style={{ gap: '6px' }}>
                        <div className="space-between">
                          <div style={{ fontSize: '0.88rem' }}>
                            <strong>{c.author?.fullName}</strong>{' '}
                            <span className="muted" style={{ fontSize: '0.78rem' }}>
                              · {formatDateTime(c.createdAt)}
                            </span>
                          </div>
                          <div className="row" style={{ gap: '4px' }}>
                            <button
                              type="button"
                              className="btn btn-ghost btn-sm"
                              onClick={() => {
                                setActiveReplyParentId(
                                  activeReplyParentId === c.id ? null : c.id
                                );
                                if (!loadedReplies) loadReplies(post.id, c.id);
                              }}
                            >
                              <CornerDownRight size={13} /> Reply ({c.replyCount || 0})
                            </button>
                            {canManageComment && (
                              <>
                                <button
                                  type="button"
                                  className="btn btn-ghost btn-sm"
                                  onClick={() =>
                                    setEditingComment({
                                      postId: post.id,
                                      id: c.id,
                                      parentCommentId: c.parentCommentId,
                                      content: c.content,
                                    })
                                  }
                                >
                                  <Edit3 size={13} />
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-ghost btn-sm"
                                  onClick={() => handleDeleteComment(post.id, c.id, null)}
                                >
                                  <Trash2 size={13} />
                                </button>
                              </>
                            )}
                          </div>
                        </div>
                        <div style={{ fontSize: '0.9rem' }}>{c.content}</div>

                        {(loadedReplies?.length > 0 || activeReplyParentId === c.id) && (
                          <div className="reply-thread stack" style={{ gap: '6px' }}>
                            {(loadedReplies || []).map((reply) => {
                              const canManageReply = reply.author?.id === user?.id || isAdmin;
                              return (
                                <div key={reply.id} className="reply-item space-between">
                                  <div>
                                    <strong>{reply.author?.fullName}:</strong> {reply.content}
                                  </div>
                                  {canManageReply && (
                                    <div className="row" style={{ gap: '4px' }}>
                                      <button
                                        type="button"
                                        className="btn btn-ghost btn-sm"
                                        onClick={() =>
                                          setEditingComment({
                                            postId: post.id,
                                            id: reply.id,
                                            parentCommentId: c.id,
                                            content: reply.content,
                                          })
                                        }
                                      >
                                        <Edit3 size={12} />
                                      </button>
                                      <button
                                        type="button"
                                        className="btn btn-ghost btn-sm"
                                        onClick={() => handleDeleteComment(post.id, reply.id, c.id)}
                                      >
                                        <Trash2 size={12} />
                                      </button>
                                    </div>
                                  )}
                                </div>
                              );
                            })}

                            {activeReplyParentId === c.id && (
                              <div className="row">
                                <input
                                  className="input"
                                  placeholder="Write a reply..."
                                  value={replyDraft[c.id] || ''}
                                  onChange={(e) =>
                                    setReplyDraft((prev) => ({ ...prev, [c.id]: e.target.value }))
                                  }
                                />
                                <button
                                  type="button"
                                  className="btn btn-primary btn-sm"
                                  onClick={() => handleAddComment(post.id, c.id)}
                                >
                                  Reply
                                </button>
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                    );
                  })}

                  <Pagination
                    pageData={commentsPage[post.id]}
                    onPageChange={(nextPage) => loadComments(post.id, nextPage)}
                  />

                  <div className="row">
                    <input
                      className="input"
                      placeholder="Write a comment..."
                      value={commentText[post.id] || ''}
                      onChange={(e) =>
                        setCommentText((prev) => ({ ...prev, [post.id]: e.target.value }))
                      }
                    />
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => handleAddComment(post.id, null)}
                    >
                      Comment
                    </button>
                  </div>
                </div>
              )}
            </article>
          );
        })
      )}

      <Pagination pageData={feedData} onPageChange={setPage} />

      {editingPost && (
        <Modal title="Edit Post" onClose={() => setEditingPost(null)}>
          <form onSubmit={handleSavePostEdit} className="stack">
            <input
              className="input"
              value={editingPost.title}
              onChange={(e) => setEditingPost((p) => ({ ...p, title: e.target.value }))}
              required
            />
            <textarea
              className="textarea"
              value={editingPost.content}
              onChange={(e) => setEditingPost((p) => ({ ...p, content: e.target.value }))}
              required
            />
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <select
                className="select"
                style={{ width: 'auto' }}
                value={editingPost.postType}
                onChange={(e) => setEditingPost((p) => ({ ...p, postType: e.target.value }))}
              >
                {POST_TYPES.filter((t) => t !== 'ANNOUNCEMENT' || isAdminOrHr).map((t) => (
                  <option key={t} value={t}>{t}</option>
                ))}
              </select>
              <select
                className="select"
                style={{ width: 'auto' }}
                value={editingPost.departmentId}
                onChange={(e) => setEditingPost((p) => ({ ...p, departmentId: e.target.value }))}
              >
                <option value="">Company-wide</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.id}>{d.name}</option>
                ))}
              </select>
              {isAdminOrHr && (
                <label className="row" style={{ gap: '6px' }}>
                  <input
                    type="checkbox"
                    checked={Boolean(editingPost.pinned)}
                    onChange={(e) => setEditingPost((p) => ({ ...p, pinned: e.target.checked }))}
                  />
                  Pinned
                </label>
              )}
            </div>
            <div className="row" style={{ justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setEditingPost(null)}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary">Save Changes</button>
            </div>
          </form>
        </Modal>
      )}

      {editingComment && (
        <Modal title="Edit Comment" onClose={() => setEditingComment(null)}>
          <form onSubmit={handleSaveCommentEdit} className="stack">
            <textarea
              className="textarea"
              value={editingComment.content}
              onChange={(e) => setEditingComment((c) => ({ ...c, content: e.target.value }))}
              required
            />
            <div className="row" style={{ justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setEditingComment(null)}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary">Save Comment</button>
            </div>
          </form>
        </Modal>
      )}

      {detailPost && (
        <Modal title={detailPost.title} onClose={() => setDetailPost(null)}>
          <div className="stack">
            <div className="muted" style={{ fontSize: '0.86rem' }}>
              {detailPost.author?.fullName} ({detailPost.author?.employeeCode}) · {detailPost.postType} ·{' '}
              {formatDateTime(detailPost.createdAt)}
            </div>
            <p style={{ margin: 0, whiteSpace: 'pre-wrap' }}>{detailPost.content}</p>
            <div style={{ borderTop: '1px solid var(--border)', paddingTop: 10 }}>
              <strong>Reaction Breakdown ({reactionBreakdown?.totalCount ?? 0} total)</strong>
              <div className="row" style={{ flexWrap: 'wrap', marginTop: 8 }}>
                {REACTIONS.map((r) => (
                  <span key={r.type} className="badge">
                    {r.emoji} {r.label}: {reactionBreakdown?.countsByType?.[r.type] || 0}
                  </span>
                ))}
              </div>
            </div>
          </div>
        </Modal>
      )}
    </div>
  );
}
