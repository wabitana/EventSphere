import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Download, RotateCcw } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, BookingSummary, PagedResponse, Payment } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function EventBookingsPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const [page, setPage] = useState(0);
  const [actionMsg, setActionMsg] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['organizer', 'bookings', eventId, page],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<BookingSummary>>>(`/organizer/events/${eventId}/bookings?page=${page}&size=15`)).data.data,
  });

  const refundMutation = useMutation({
    mutationFn: async (booking: BookingSummary) => {
      setActionMsg(null);
      const payRes = await apiClient.get<ApiResponse<Payment[]>>(`/payments/booking/${booking.id}`);
      const succeeded = payRes.data.data.find((p) => p.status === 'SUCCEEDED' || p.status === 'PARTIALLY_REFUNDED');
      if (!succeeded) {
        throw new Error('No refundable payment record found for this booking');
      }
      const remaining = succeeded.amount - succeeded.refundedAmount;
      await apiClient.post(`/payments/${succeeded.paymentReference}/refund`, {
        amount: remaining,
        reason: 'Organizer issued refund',
      });
    },
    onSuccess: () => {
      setActionMsg('Refund processed successfully.');
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'bookings', eventId] });
    },
    onError: (err) => setActionMsg(getApiErrorMessage(err)),
  });

  const exportCsv = async () => {
    if (!eventId) return;
    try {
      setActionMsg(null);
      const res = await apiClient.get<Blob>(`/organizer/events/${eventId}/bookings/export`, { responseType: 'blob' });
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = `event-${eventId}-bookings.csv`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      setActionMsg(getApiErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Event Bookings</h1>
          <p className="text-sm text-slate-600">Inspect reservations, gross/fee/net amounts, and issue refunds.</p>
        </div>
        <button
          type="button"
          onClick={() => void exportCsv()}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          <Download className="h-4 w-4" /> Export Bookings CSV
        </button>
      </div>

      {actionMsg && <p className="rounded-lg bg-slate-100 p-3 text-sm text-slate-800">{actionMsg}</p>}

      {query.isLoading ? (
        <LoadingState label="Loading bookings..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No bookings yet" description="Attendee reservations for this event will appear here." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Reference</th>
                <th className="px-4 py-3">Created</th>
                <th className="px-4 py-3">Gross / Net</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((b) => (
                <tr key={b.id}>
                  <td className="px-4 py-3 font-mono text-xs font-semibold">{b.bookingReference}</td>
                  <td className="px-4 py-3 text-xs text-slate-600">{formatEventDate(b.createdAt)}</td>
                  <td className="px-4 py-3 text-xs">
                    <span className="font-semibold text-slate-900">{formatCurrency(b.grossAmount, b.currency)}</span>
                    <span className="block text-slate-500">Net: {formatCurrency(b.netAmount, b.currency)}</span>
                  </td>
                  <td className="px-4 py-3"><StatusBadge status={b.status} /></td>
                  <td className="px-4 py-3 text-right">
                    {b.status === 'CONFIRMED' && b.grossAmount > 0 && (
                      <button
                        type="button"
                        disabled={refundMutation.isPending}
                        onClick={() => refundMutation.mutate(b)}
                        className="inline-flex items-center gap-1 rounded-lg border border-purple-300 px-2.5 py-1 text-xs font-semibold text-purple-700 hover:bg-purple-50"
                      >
                        <RotateCcw className="h-3.5 w-3.5" /> Refund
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
