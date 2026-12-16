import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Mail, Send, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, BroadcastMessage, PagedResponse, UserSummary } from '../../types/api';
import { EmptyState, LoadingState } from '../../components/ui/Feedback';

export function AdminBroadcastPage() {
  const queryClient = useQueryClient();
  const [targetMode, setTargetMode] = useState<'USER' | 'ROLE' | 'USER_IDS'>('ROLE');
  const [targetRole, setTargetRole] = useState('ALL_USERS');
  const [recipientEmail, setRecipientEmail] = useState('');
  const [selectedUserIds, setSelectedUserIds] = useState<string[]>([]);
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [feedback, setFeedback] = useState<{ ok: boolean; text: string } | null>(null);

  const usersQuery = useQuery({
    queryKey: ['admin', 'users-picker'],
    enabled: targetMode === 'USER_IDS',
    queryFn: async () => (await apiClient.get<ApiResponse<PagedResponse<UserSummary>>>('/admin/users?size=100')).data.data.content,
  });

  const historyQuery = useQuery({
    queryKey: ['admin', 'broadcasts'],
    queryFn: async () => (await apiClient.get<ApiResponse<PagedResponse<BroadcastMessage>>>('/admin/notifications/history?size=20')).data.data,
  });

  const sendMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setFeedback(null);
      const res = await apiClient.post<ApiResponse<BroadcastMessage>>('/admin/notifications/send', {
        targetMode,
        targetRole: targetMode === 'ROLE' ? targetRole : null,
        recipientEmail: targetMode === 'USER' ? recipientEmail : null,
        recipientUserIds: targetMode === 'USER_IDS' ? selectedUserIds : null,
        subject,
        body,
      });
      return res.data.data;
    },
    onSuccess: (sent) => {
      setSubject('');
      setBody('');
      setRecipientEmail('');
      setSelectedUserIds([]);
      setFeedback({
        ok: true,
        text: `Delivered to ${sent.recipientCount} recipient(s) (${sent.emailedCount} SMTP emails queued).`,
      });
      void queryClient.invalidateQueries({ queryKey: ['admin', 'broadcasts'] });
    },
    onError: (err) => setFeedback({ ok: false, text: getApiErrorMessage(err) }),
  });

  const toggleUser = (id: string) => {
    setSelectedUserIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  return (
    <div className="space-y-8">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
          <Mail className="h-6 w-6 text-indigo-600" /> Admin Notifications &amp; Email Dispatch
        </h1>
        <p className="text-sm text-slate-600">
          Send platform announcements and emails individually, to a selected batch of users, or across an entire role group.
        </p>
      </div>

      {feedback && (
        <div className={`rounded-xl border p-3.5 text-sm ${feedback.ok ? 'border-emerald-200 bg-emerald-50 text-emerald-800' : 'border-rose-200 bg-rose-50 text-rose-700'}`}>
          {feedback.text}
        </div>
      )}

      <form onSubmit={(e) => sendMutation.mutate(e)} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="block text-xs font-semibold text-slate-600">Target Mode</label>
            <select value={targetMode} onChange={(e) => setTargetMode(e.target.value as 'USER' | 'ROLE' | 'USER_IDS')} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
              <option value="ROLE">Role Group / All Users (Batch)</option>
              <option value="USER_IDS">Select Specific Users (Custom Batch)</option>
              <option value="USER">Single Individual User (by Email)</option>
            </select>
          </div>

          {targetMode === 'ROLE' && (
            <div>
              <label className="block text-xs font-semibold text-slate-600">Audience Role</label>
              <select value={targetRole} onChange={(e) => setTargetRole(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                <option value="ALL_USERS">All Active Platform Users</option>
                <option value="ORGANIZER">All Event Organizers</option>
                <option value="ATTENDEE">All Attendees</option>
                <option value="EVENT_STAFF">All Event Staff</option>
                <option value="SUPER_ADMIN">All Super Admins</option>
              </select>
            </div>
          )}

          {targetMode === 'USER' && (
            <div>
              <label className="block text-xs font-semibold text-slate-600">Recipient Email</label>
              <input type="email" required value={recipientEmail} onChange={(e) => setRecipientEmail(e.target.value)} placeholder="user@example.com" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
          )}
        </div>

        {targetMode === 'USER_IDS' && (
          <div className="max-h-48 space-y-1 overflow-y-auto rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs">
            <p className="mb-1 flex items-center gap-1 font-semibold text-slate-700">
              <Users className="h-3.5 w-3.5" /> Select Recipients ({selectedUserIds.length} chosen)
            </p>
            {usersQuery.data?.map((u) => (
              <label key={u.id} className="flex cursor-pointer items-center gap-2 rounded px-2 py-1 hover:bg-white">
                <input type="checkbox" checked={selectedUserIds.includes(u.id)} onChange={() => toggleUser(u.id)} />
                <span className="font-semibold text-slate-800">{u.fullName}</span>
                <span className="text-slate-500">({u.email} · {u.role})</span>
              </label>
            ))}
          </div>
        )}

        <div>
          <label className="block text-xs font-semibold text-slate-600">Email &amp; Notification Subject</label>
          <input required value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="Important platform notice..." className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-600">Message Body</label>
          <textarea required rows={4} value={body} onChange={(e) => setBody(e.target.value)} placeholder="Write your message..." className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
        </div>

        <button type="submit" disabled={sendMutation.isPending} className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50">
          <Send className="h-4 w-4" /> {sendMutation.isPending ? 'Dispatching...' : 'Send Notifications & Emails'}
        </button>
      </form>

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="text-base font-bold text-slate-900">Sent Broadcast History</h2>
        {historyQuery.isLoading ? (
          <LoadingState label="Loading dispatch history..." />
        ) : !historyQuery.data?.content.length ? (
          <EmptyState title="No broadcasts sent yet" description="Dispatched announcements and batch emails appear here." />
        ) : (
          <div className="mt-3 divide-y divide-slate-100 text-xs">
            {historyQuery.data.content.map((b) => (
              <div key={b.id} className="py-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-bold text-slate-900">{b.subject}</span>
                  <span className="text-slate-500">{formatEventDate(b.createdAt)}</span>
                </div>
                <p className="mt-0.5 text-slate-600">{b.targetSummary} · {b.recipientCount} notified · {b.emailedCount} emailed</p>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
