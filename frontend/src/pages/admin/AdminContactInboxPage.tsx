import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { MessageSquare, Send, X } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, ContactMessage, ContactMessageStatus, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function AdminContactInboxPage() {
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [replyTarget, setReplyTarget] = useState<ContactMessage | null>(null);
  const [replyText, setReplyText] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'contact-messages', statusFilter, page],
    queryFn: async () => {
      const s = statusFilter ? `&status=${statusFilter}` : '';
      return (await apiClient.get<ApiResponse<PagedResponse<ContactMessage>>>(`/admin/contact-messages?page=${page}&size=15${s}`)).data.data;
    },
  });

  const replyMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      if (!replyTarget) return;
      await apiClient.post(`/admin/contact-messages/${replyTarget.id}/reply`, { reply: replyText });
    },
    onSuccess: () => {
      setReplyTarget(null);
      setReplyText('');
      setFeedback('Reply sent via email and inquiry marked RESOLVED.');
      void queryClient.invalidateQueries({ queryKey: ['admin', 'contact-messages'] });
    },
    onError: (err) => setFeedback(getApiErrorMessage(err)),
  });

  const statusMutation = useMutation({
    mutationFn: async ({ id, status }: { id: string; status: ContactMessageStatus }) => {
      await apiClient.patch(`/admin/contact-messages/${id}/status`, { status });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'contact-messages'] }),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
            <MessageSquare className="h-6 w-6 text-indigo-600" /> Support Inquiries Inbox
          </h1>
          <p className="text-sm text-slate-600">Review public contact form submissions and reply directly via email.</p>
        </div>
        <select value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value); setPage(0); }} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
          <option value="">All Statuses</option>
          <option value="OPEN">OPEN</option>
          <option value="IN_PROGRESS">IN_PROGRESS</option>
          <option value="RESOLVED">RESOLVED</option>
        </select>
      </div>

      {feedback && <div className="rounded-xl bg-slate-100 p-3 text-sm text-slate-800">{feedback}</div>}

      {query.isLoading ? (
        <LoadingState label="Loading inquiries..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data?.content.length ? (
        <EmptyState title="No inquiries found" description="Submitted contact form messages will appear here." />
      ) : (
        <div className="space-y-3">
          {query.data.content.map((m) => (
            <div key={m.id} className="space-y-2 rounded-2xl border border-slate-200 bg-white p-5">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-bold text-slate-900">{m.subject}</span>
                    <StatusBadge status={m.status} />
                    <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-600">{m.category}</span>
                  </div>
                  <p className="text-xs text-slate-500">
                    From: {m.senderName} ({m.senderEmail}) · {formatEventDate(m.createdAt)}
                  </p>
                </div>
                <div className="flex gap-2">
                  {m.status === 'OPEN' && (
                    <button type="button" onClick={() => statusMutation.mutate({ id: m.id, status: 'IN_PROGRESS' })} className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700">
                      Mark In Progress
                    </button>
                  )}
                  <button type="button" onClick={() => setReplyTarget(m)} className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1 text-xs font-semibold text-white">
                    <Send className="h-3.5 w-3.5" /> Reply via Email
                  </button>
                </div>
              </div>
              <p className="text-sm text-slate-700">{m.message}</p>
              {m.adminReply && (
                <div className="rounded-lg bg-emerald-50 p-3 text-xs text-emerald-900">
                  <strong>Reply sent:</strong> {m.adminReply}
                </div>
              )}
            </div>
          ))}
          <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
        </div>
      )}

      {replyTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={(e) => replyMutation.mutate(e)} className="w-full max-w-md space-y-3 rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">Reply to {replyTarget.senderEmail}</h2>
              <button type="button" onClick={() => setReplyTarget(null)}><X className="h-5 w-5 text-slate-400" /></button>
            </div>
            <textarea required rows={4} value={replyText} onChange={(e) => setReplyText(e.target.value)} placeholder="Type your response..." className="w-full rounded-lg border border-slate-300 p-3 text-sm" />
            <button type="submit" disabled={replyMutation.isPending} className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white">Send Email Reply &amp; Resolve</button>
          </form>
        </div>
      )}
    </div>
  );
}
