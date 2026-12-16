import { useState, type FormEvent } from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { MessageCircle, UserPlus, UserX } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, StaffAssignment } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';
import { QuickChatDrawer, type QuickChatTarget } from '../../components/chat/QuickChatDrawer';

export function StaffManagementPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const queryClient = useQueryClient();

  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');
  const [password, setPassword] = useState('');
  const [errMsg, setErrMsg] = useState<string | null>(null);
  const [chatTarget, setChatTarget] = useState<QuickChatTarget | null>(null);

  const query = useQuery({
    queryKey: ['organizer', 'staff', eventId],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<StaffAssignment[]>>(`/organizer/events/${eventId}/staff`)).data.data,
  });

  const assignMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/staff`, {
        email,
        fullName: fullName.trim() || null,
        password: password || null,
      });
    },
    onSuccess: () => {
      setEmail('');
      setFullName('');
      setPassword('');
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'staff', eventId] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const revokeMutation = useMutation({
    mutationFn: async (staffUserId: string) => {
      await apiClient.delete(`/organizer/events/${eventId}/staff/${staffUserId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['organizer', 'staff', eventId] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Event Staff Management</h1>
        <p className="text-sm text-slate-600">
          Assign existing staff accounts or provision new gate check-in staff for this event.
        </p>
      </div>

      {errMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errMsg}</div>}

      <form onSubmit={(e) => assignMutation.mutate(e)} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <UserPlus className="h-4 w-4 text-indigo-600" /> Assign Staff Member
        </h2>
        <div className="grid gap-3 sm:grid-cols-3">
          <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="staff@example.com" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input value={fullName} onChange={(e) => setFullName(e.target.value)} placeholder="Full Name (if new account)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Initial Password (if new)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
        </div>
        <button type="submit" disabled={assignMutation.isPending} className="rounded-xl bg-indigo-600 px-5 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
          {assignMutation.isPending ? 'Assigning...' : 'Assign Staff'}
        </button>
      </form>

      {query.isLoading ? (
        <LoadingState label="Loading staff assignments..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.length === 0 ? (
        <EmptyState title="No staff assigned" description="Assign check-in staff above to grant gate scanner access." />
      ) : (
        <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white">
          {query.data.map((s) => (
            <div key={s.id} className="flex items-center justify-between p-4">
              <div>
                <p className="font-semibold text-slate-900">{s.staffFullName}</p>
                <p className="text-xs text-slate-500">{s.staffEmail}</p>
              </div>
              <div className="flex items-center gap-2">
                <StatusBadge status={s.active ? 'ACTIVE' : 'SUSPENDED'} />
                <button
                  type="button"
                  onClick={() =>
                    setChatTarget({
                      targetUserId: s.staffUserId,
                      recipientName: s.staffFullName,
                      recipientRoleLabel: 'Event Staff',
                      eventId,
                      subject: 'Event Gate Staff Coordination',
                    })
                  }
                  className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  <MessageCircle className="h-3.5 w-3.5" /> Chat
                </button>
                {s.active && (
                  <button
                    type="button"
                    onClick={() => revokeMutation.mutate(s.staffUserId)}
                    className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                  >
                    <UserX className="h-3.5 w-3.5" /> Revoke
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <QuickChatDrawer target={chatTarget} onClose={() => setChatTarget(null)} />
    </div>
  );
}
