import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CreditCard, XCircle } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, BookingSummary, PagedResponse, Payment } from '../../types/api';
import {
  EmptyState,
  ErrorState,
  LoadingState,
  PaginationControls,
  StatusBadge,
} from '../../components/ui/Feedback';

export function MyBookingsPage() {
  const [page, setPage] = useState(0);
  const [actionError, setActionError] = useState<string | null>(null);
  const queryClient = useQueryClient();
  const navigate = useNavigate();

  const query = useQuery({
    queryKey: ['bookings', 'me', page],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<BookingSummary>>>(`/bookings/me?page=${page}&size=10`);
      return res.data.data;
    },
  });

  const cancelMutation = useMutation({
    mutationFn: async (bookingId: string) => {
      setActionError(null);
      await apiClient.post(`/bookings/${bookingId}/cancel`, { reason: 'Cancelled by attendee' });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['bookings', 'me'] });
      void queryClient.invalidateQueries({ queryKey: ['tickets', 'me'] });
    },
    onError: (err) => setActionError(getApiErrorMessage(err)),
  });

  const payMutation = useMutation({
    mutationFn: async (bookingId: string) => {
      setActionError(null);
      const res = await apiClient.post<ApiResponse<Payment>>(
        '/payments/initialize',
        {
          bookingId,
          provider: 'SANDBOX',
          returnUrl: `${window.location.origin}/attendee/bookings`,
        },
        { headers: { 'Idempotency-Key': crypto.randomUUID() } }
      );
      return res.data.data;
    },
    onSuccess: (payment) => {
      navigate(
        `/checkout/sandbox?ref=${encodeURIComponent(payment.paymentReference)}&booking=${encodeURIComponent(payment.bookingReference)}`
      );
    },
    onError: (err) => setActionError(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">My Bookings</h1>
        <p className="text-sm text-slate-600">Review reservation status, complete pending payments, or cancel.</p>
      </div>

      {actionError && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{actionError}</div>
      )}

      {query.isLoading ? (
        <LoadingState label="Loading bookings..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No bookings found" description="Discover events and book tickets to see them here." />
      ) : (
        <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-3">Reference</th>
                  <th className="px-4 py-3">Event</th>
                  <th className="px-4 py-3">Total</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {query.data.content.map((b) => (
                  <tr key={b.id}>
                    <td className="px-4 py-3 font-mono text-xs font-semibold text-slate-800">{b.bookingReference}</td>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-slate-900">{b.eventTitle}</p>
                      <p className="text-xs text-slate-500">{formatEventDate(b.eventStartAt)}</p>
                    </td>
                    <td className="px-4 py-3 font-semibold text-slate-900">
                      {formatCurrency(b.grossAmount, b.currency)}
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge status={b.status} />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="flex justify-end gap-2">
                        {b.status === 'PENDING' && (
                          <button
                            type="button"
                            disabled={payMutation.isPending}
                            onClick={() => payMutation.mutate(b.id)}
                            className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                          >
                            <CreditCard className="h-3.5 w-3.5" /> Pay Now
                          </button>
                        )}
                        {(b.status === 'PENDING' || (b.status === 'CONFIRMED' && b.grossAmount === 0)) && (
                          <button
                            type="button"
                            disabled={cancelMutation.isPending}
                            onClick={() => cancelMutation.mutate(b.id)}
                            className="inline-flex items-center gap-1 rounded-lg border border-rose-300 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                          >
                            <XCircle className="h-3.5 w-3.5" /> Cancel
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="px-4 pb-4">
            <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
          </div>
        </div>
      )}
    </div>
  );
}
