import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { XCircle } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, BookingSummary, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function AdminBookingsPage() {
  const [page, setPage] = useState(0);
  const [msg, setMsg] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'bookings', page],
    queryFn: async () => (await apiClient.get<ApiResponse<PagedResponse<BookingSummary>>>(`/admin/bookings?page=${page}&size=20`)).data.data,
  });

  const cancelMutation = useMutation({
    mutationFn: async (bookingId: string) => {
      setMsg(null);
      await apiClient.post(`/admin/bookings/${bookingId}/cancel`, { reason: 'Cancelled by administrator' });
    },
    onSuccess: () => {
      setMsg('Booking cancelled and tickets released.');
      void queryClient.invalidateQueries({ queryKey: ['admin', 'bookings'] });
    },
    onError: (err) => setMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Platform Bookings Oversight</h1>
        <p className="text-sm text-slate-600">Inspect every reservation across the platform and intervene if needed.</p>
      </div>

      {msg && <div className="rounded-lg bg-slate-100 p-3 text-sm text-slate-800">{msg}</div>}

      {query.isLoading ? (
        <LoadingState label="Loading bookings..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data?.content.length ? (
        <EmptyState title="No bookings yet" description="Platform bookings will appear here." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Ref</th>
                <th className="px-4 py-3">Event</th>
                <th className="px-4 py-3">Gross</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Created</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((b) => (
                <tr key={b.id}>
                  <td className="px-4 py-3 font-mono text-xs font-semibold">{b.bookingReference}</td>
                  <td className="px-4 py-3 font-medium text-slate-900">{b.eventTitle}</td>
                  <td className="px-4 py-3 font-semibold">{formatCurrency(b.grossAmount, b.currency)}</td>
                  <td className="px-4 py-3"><StatusBadge status={b.status} /></td>
                  <td className="px-4 py-3 text-xs text-slate-500">{formatEventDate(b.createdAt)}</td>
                  <td className="px-4 py-3 text-right">
                    {(b.status === 'PENDING' || b.status === 'CONFIRMED') && (
                      <button
                        type="button"
                        onClick={() => cancelMutation.mutate(b.id)}
                        className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                      >
                        <XCircle className="h-3.5 w-3.5" /> Cancel
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="px-4 pb-4">
            <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
          </div>
        </div>
      )}
    </div>
  );
}
