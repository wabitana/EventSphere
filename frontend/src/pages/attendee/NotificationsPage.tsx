import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CheckCheck } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, NotificationItem, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls } from '../../components/ui/Feedback';

export function NotificationsPage() {
  const [page, setPage] = useState(0);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['notifications', 'me', page],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<NotificationItem>>>(`/notifications/me?page=${page}&size=15`);
      return res.data.data;
    },
  });

  const markReadMutation = useMutation({
    mutationFn: async (id: string) => {
      await apiClient.post(`/notifications/${id}/read`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['notifications', 'me'] }),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Notifications</h1>
        <p className="text-sm text-slate-600">Booking confirmations, ticket deliveries, and event reminders.</p>
      </div>

      {query.isLoading ? (
        <LoadingState label="Loading notifications..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No notifications yet" description="Account and ticket alerts will appear here." />
      ) : (
        <div className="space-y-3">
          {query.data.content.map((n) => (
            <div
              key={n.id}
              className={`flex items-start justify-between gap-4 rounded-xl border p-4 ${
                n.read ? 'border-slate-200 bg-white' : 'border-indigo-200 bg-indigo-50/40'
              }`}
            >
              <div className="flex gap-3">
                <Bell className={`mt-0.5 h-5 w-5 shrink-0 ${n.read ? 'text-slate-400' : 'text-indigo-600'}`} />
                <div>
                  <p className="text-sm font-bold text-slate-900">{n.title}</p>
                  <p className="mt-0.5 text-sm text-slate-600">{n.message}</p>
                  <p className="mt-1 text-xs text-slate-400">{formatEventDate(n.createdAt)}</p>
                </div>
              </div>
              {!n.read && (
                <button
                  type="button"
                  onClick={() => markReadMutation.mutate(n.id)}
                  className="inline-flex shrink-0 items-center gap-1 rounded-lg border border-indigo-200 bg-white px-2.5 py-1 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
                >
                  <CheckCheck className="h-3.5 w-3.5" /> Mark Read
                </button>
              )}
            </div>
          ))}
          <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
