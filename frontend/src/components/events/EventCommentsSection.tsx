import { useState, type FormEvent } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CornerDownRight, Edit3, MessageCircle, Send, Trash2 } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import { useAuth } from '../../context/AuthContext';
import type { ApiResponse, EventComment, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls } from '../ui/Feedback';

interface EventCommentsSectionProps {
  eventId: string;
  eventTimezone: string;
  organizerId: string;
  onCountChange?: () => void;
}

export function EventCommentsSection({
  eventId,
  eventTimezone,
  organizerId,
  onCountChange,
}: EventCommentsSectionProps) {
  const { user, isAuthenticated } = useAuth();
  const location = useLocation();
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [newComment, setNewComment] = useState('');
  const [replyingToId, setReplyingToId] = useState<string | null>(null);
  const [replyText, setReplyText] = useState('');
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editText, setEditText] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const commentsQuery = useQuery({
    queryKey: ['events', eventId, 'comments', page],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<EventComment>>>(`/events/${eventId}/interactions/comments?page=${page}&size=10`)).data.data,
  });

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'comments'] });
    void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'interactions'] });
    onCountChange?.();
  };

  const addMutation = useMutation({
    mutationFn: async (payload: { parentCommentId: string | null; content: string }) => {
      setErrorMsg(null);
      await apiClient.post(`/events/${eventId}/interactions/comments`, payload);
    },
    onSuccess: (_data, vars) => {
      if (vars.parentCommentId) {
        setReplyingToId(null);
        setReplyText('');
      } else {
        setNewComment('');
        setPage(0);
      }
      invalidateAll();
    },
    onError: (err) => setErrorMsg(getApiErrorMessage(err)),
  });

  const editMutation = useMutation({
    mutationFn: async (payload: { commentId: string; content: string }) => {
      setErrorMsg(null);
      await apiClient.put(`/events/${eventId}/interactions/comments/${payload.commentId}`, {
        content: payload.content,
      });
    },
    onSuccess: () => {
      setEditingId(null);
      setEditText('');
      invalidateAll();
    },
    onError: (err) => setErrorMsg(getApiErrorMessage(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: async (commentId: string) => {
      setErrorMsg(null);
      await apiClient.delete(`/events/${eventId}/interactions/comments/${commentId}`);
    },
    onSuccess: () => invalidateAll(),
    onError: (err) => setErrorMsg(getApiErrorMessage(err)),
  });

  const canDelete = (c: EventComment) => {
    if (!user) return false;
    return user.id === c.authorId || user.id === organizerId || user.role === 'SUPER_ADMIN';
  };

  const canEdit = (c: EventComment) => Boolean(user && user.id === c.authorId);

  const submitTopLevel = (e: FormEvent) => {
    e.preventDefault();
    if (!newComment.trim()) return;
    addMutation.mutate({ parentCommentId: null, content: newComment.trim() });
  };

  const renderComment = (comment: EventComment, isReply = false) => {
    const isEditing = editingId === comment.id;
    return (
      <div
        key={comment.id}
        className={`rounded-xl border p-4 ${
          isReply ? 'border-slate-200 bg-white' : 'border-slate-200 bg-slate-50/70'
        }`}
      >
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-sm font-bold text-slate-900">{comment.authorName}</span>
            {comment.organizerAuthor && (
              <span className="rounded-full bg-indigo-100 px-2 py-0.5 text-[11px] font-semibold text-indigo-700">
                Organizer
              </span>
            )}
            <span className="text-xs text-slate-500">
              {formatEventDate(comment.createdAt, eventTimezone)}
            </span>
            {comment.edited && <span className="text-[11px] italic text-slate-400">(edited)</span>}
          </div>

          <div className="flex items-center gap-2 text-xs">
            {!isReply && isAuthenticated && (
              <button
                type="button"
                onClick={() => {
                  setReplyingToId(replyingToId === comment.id ? null : comment.id);
                  setReplyText('');
                }}
                className="inline-flex items-center gap-1 font-semibold text-indigo-600 hover:underline"
              >
                <CornerDownRight className="h-3.5 w-3.5" /> Reply
              </button>
            )}
            {canEdit(comment) && (
              <button
                type="button"
                onClick={() => {
                  setEditingId(isEditing ? null : comment.id);
                  setEditText(comment.content);
                }}
                className="inline-flex items-center gap-1 font-semibold text-slate-600 hover:text-slate-900"
              >
                <Edit3 className="h-3.5 w-3.5" /> Edit
              </button>
            )}
            {canDelete(comment) && (
              <button
                type="button"
                disabled={deleteMutation.isPending}
                onClick={() => deleteMutation.mutate(comment.id)}
                className="inline-flex items-center gap-1 font-semibold text-rose-600 hover:text-rose-700"
              >
                <Trash2 className="h-3.5 w-3.5" /> Delete
              </button>
            )}
          </div>
        </div>

        {isEditing ? (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!editText.trim()) return;
              editMutation.mutate({ commentId: comment.id, content: editText.trim() });
            }}
            className="mt-3 space-y-2"
          >
            <textarea
              rows={2}
              maxLength={2000}
              value={editText}
              onChange={(e) => setEditText(e.target.value)}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            />
            <div className="flex gap-2">
              <button
                type="submit"
                disabled={editMutation.isPending}
                className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
              >
                Save Edit
              </button>
              <button
                type="button"
                onClick={() => setEditingId(null)}
                className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700"
              >
                Cancel
              </button>
            </div>
          </form>
        ) : (
          <p className="mt-2 whitespace-pre-line text-sm text-slate-700">{comment.content}</p>
        )}

        {replyingToId === comment.id && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!replyText.trim()) return;
              addMutation.mutate({ parentCommentId: comment.id, content: replyText.trim() });
            }}
            className="mt-3 flex gap-2 border-t border-slate-200 pt-3"
          >
            <input
              type="text"
              maxLength={2000}
              value={replyText}
              onChange={(e) => setReplyText(e.target.value)}
              placeholder={`Reply to ${comment.authorName}...`}
              className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
            />
            <button
              type="submit"
              disabled={addMutation.isPending || !replyText.trim()}
              className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              <Send className="h-3.5 w-3.5" /> Reply
            </button>
          </form>
        )}

        {comment.replies && comment.replies.length > 0 && (
          <div className="mt-3 space-y-2.5 border-l-2 border-indigo-200 pl-4">
            {comment.replies.map((reply) => renderComment(reply, true))}
          </div>
        )}
      </div>
    );
  };

  return (
    <div id="comments" className="scroll-mt-24 rounded-2xl border border-slate-200 bg-white p-6">
      <div className="flex items-center justify-between gap-2">
        <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
          <MessageCircle className="h-5 w-5 text-indigo-600" /> Comments &amp; Community Discussion
        </h2>
      </div>

      {errorMsg && (
        <p className="mt-3 rounded-lg border border-rose-200 bg-rose-50 p-2.5 text-xs font-medium text-rose-700">
          {errorMsg}
        </p>
      )}

      {isAuthenticated ? (
        <form onSubmit={submitTopLevel} className="mt-4 space-y-2.5">
          <textarea
            rows={3}
            maxLength={2000}
            value={newComment}
            onChange={(e) => setNewComment(e.target.value)}
            placeholder="Ask a question, share excitement, or comment on this event..."
            className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none"
          />
          <div className="flex items-center justify-between">
            <span className="text-xs text-slate-400">{newComment.length}/2000</span>
            <button
              type="submit"
              disabled={addMutation.isPending || !newComment.trim()}
              className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              <Send className="h-3.5 w-3.5" />
              {addMutation.isPending ? 'Posting...' : 'Post Comment'}
            </button>
          </div>
        </form>
      ) : (
        <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm">
          <span className="text-slate-600">Want to ask a question or join the conversation?</span>
          <Link
            to="/login"
            state={{ from: `${location.pathname}#comments` }}
            className="rounded-lg bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
          >
            Sign In to Comment
          </Link>
        </div>
      )}

      <div className="mt-5">
        {commentsQuery.isLoading ? (
          <LoadingState label="Loading comments..." />
        ) : commentsQuery.isError ? (
          <ErrorState message={getApiErrorMessage(commentsQuery.error)} />
        ) : !commentsQuery.data || commentsQuery.data.content.length === 0 ? (
          <EmptyState
            title="No comments yet"
            description="Be the first to ask a question or share thoughts about this event."
          />
        ) : (
          <div className="space-y-3">
            {commentsQuery.data.content.map((c) => renderComment(c))}
            <PaginationControls
              page={commentsQuery.data.page}
              totalPages={commentsQuery.data.totalPages}
              onPageChange={setPage}
            />
          </div>
        )}
      </div>
    </div>
  );
}
