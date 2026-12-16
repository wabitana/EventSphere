import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Clock, CreditCard, FileText, MessageCircle, Printer, X, XCircle } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, BookingDetail, BookingSummary, PagedResponse, Payment } from '../../types/api';
import { QuickChatDrawer, type QuickChatTarget } from '../../components/chat/QuickChatDrawer';
import {
  EmptyState,
  ErrorState,
  LoadingState,
  PaginationControls,
  StatusBadge,
} from '../../components/ui/Feedback';

export function MyBookingsPage() {
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [receiptBooking, setReceiptBooking] = useState<BookingDetail | null>(null);
  const [receiptLoading, setReceiptLoading] = useState(false);
  const [chatTarget, setChatTarget] = useState<QuickChatTarget | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const queryClient = useQueryClient();
  const navigate = useNavigate();

  const openReceipt = async (bookingId: string) => {
    try {
      setActionError(null);
      setReceiptLoading(true);
      const res = await apiClient.get<ApiResponse<BookingDetail>>(`/bookings/${bookingId}`);
      setReceiptBooking(res.data.data);
    } catch (err) {
      setActionError(getApiErrorMessage(err));
    } finally {
      setReceiptLoading(false);
    }
  };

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
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">My Bookings</h1>
          <p className="text-sm text-slate-600">Review reservation status, view printable receipts, complete pending payments, or cancel.</p>
        </div>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="ALL">All Statuses</option>
          <option value="PENDING">Pending Payment</option>
          <option value="CONFIRMED">Confirmed</option>
          <option value="EXPIRED">Expired</option>
          <option value="CANCELLED">Cancelled</option>
          <option value="REFUNDED">Refunded</option>
        </select>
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
                {query.data.content
                  .filter((b) => statusFilter === 'ALL' || b.status === statusFilter)
                  .map((b) => (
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
                      {b.status === 'PENDING' && b.expiresAt && (
                        <p className="mt-1 inline-flex items-center gap-1 text-[11px] text-amber-700">
                          <Clock className="h-3 w-3" /> Expires {formatEventDate(b.expiresAt)}
                        </p>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="flex justify-end gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            setChatTarget({
                              recipientName: `${b.eventTitle} Organizer`,
                              recipientRoleLabel: 'Organizer',
                              eventId: b.eventId,
                              subject: `Booking ${b.bookingReference}`,
                            })
                          }
                          className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                        >
                          <MessageCircle className="h-3.5 w-3.5" /> Chat
                        </button>
                        <button
                          type="button"
                          disabled={receiptLoading}
                          onClick={() => void openReceipt(b.id)}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <FileText className="h-3.5 w-3.5" /> Receipt
                        </button>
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

      {receiptBooking && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="w-full max-w-lg rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-start justify-between border-b border-slate-200 pb-3">
              <div>
                <p className="font-mono text-xs font-semibold text-indigo-600">
                  BOOKING RECEIPT · {receiptBooking.bookingReference}
                </p>
                <h2 className="mt-1 text-lg font-bold text-slate-900">{receiptBooking.eventTitle}</h2>
                <p className="text-xs text-slate-500">
                  {formatEventDate(receiptBooking.eventStartAt, receiptBooking.eventTimezone)}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setReceiptBooking(null)}
                className="rounded-lg p-1 text-slate-500 hover:bg-slate-100 print:hidden"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="mt-4 space-y-2 text-xs text-slate-600">
              <div className="flex justify-between">
                <span>Attendee</span>
                <span className="font-semibold text-slate-900">
                  {receiptBooking.attendeeName} ({receiptBooking.attendeeEmail})
                </span>
              </div>
              <div className="flex justify-between">
                <span>Status</span>
                <StatusBadge status={receiptBooking.status} />
              </div>
              <div className="flex justify-between">
                <span>Booked At</span>
                <span>{formatEventDate(receiptBooking.createdAt)}</span>
              </div>
              {receiptBooking.confirmedAt && (
                <div className="flex justify-between">
                  <span>Confirmed At</span>
                  <span>{formatEventDate(receiptBooking.confirmedAt)}</span>
                </div>
              )}
            </div>

            <div className="mt-4 overflow-hidden rounded-xl border border-slate-200">
              <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
                <thead className="bg-slate-50 font-semibold text-slate-500">
                  <tr>
                    <th className="px-3 py-2">Ticket Tier</th>
                    <th className="px-3 py-2">Qty</th>
                    <th className="px-3 py-2 text-right">Subtotal</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {receiptBooking.items.map((item) => (
                    <tr key={item.id}>
                      <td className="px-3 py-2 font-medium text-slate-800">{item.ticketTypeName}</td>
                      <td className="px-3 py-2 text-slate-600">{item.quantity}</td>
                      <td className="px-3 py-2 text-right font-semibold text-slate-900">
                        {formatCurrency(item.subtotal, item.currency)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mt-4 space-y-1 border-t border-slate-200 pt-3 text-sm">
              {receiptBooking.promoCode && (
                <div className="flex justify-between text-xs text-emerald-700">
                  <span>Promo ({receiptBooking.promoCode})</span>
                  <span>-{formatCurrency(receiptBooking.discountAmount ?? 0, receiptBooking.currency)}</span>
                </div>
              )}
              <div className="flex justify-between font-bold text-slate-900">
                <span>Total Paid</span>
                <span>{formatCurrency(receiptBooking.grossAmount, receiptBooking.currency)}</span>
              </div>
            </div>

            <div className="mt-5 flex justify-end gap-2 print:hidden">
              <button
                type="button"
                onClick={() => window.print()}
                className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
              >
                <Printer className="h-4 w-4" /> Print Receipt
              </button>
            </div>
          </div>
        </div>
      )}

      <QuickChatDrawer target={chatTarget} onClose={() => setChatTarget(null)} />
    </div>
  );
}
