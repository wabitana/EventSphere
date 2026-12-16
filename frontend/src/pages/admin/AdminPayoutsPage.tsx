import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, CheckCircle2, Wallet, X, XCircle } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, PagedResponse, PayoutRequestItem, PayoutStatus } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function AdminPayoutsPage() {
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [page, setPage] = useState(0);
  const [reviewTarget, setReviewTarget] = useState<PayoutRequestItem | null>(null);
  const [reviewStatus, setReviewStatus] = useState<PayoutStatus>('PAID');
  const [referenceCode, setReferenceCode] = useState('');
  const [adminNotes, setAdminNotes] = useState('');
  const [msg, setMsg] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'payouts', statusFilter, page],
    queryFn: async () => {
      const s = statusFilter ? `&status=${statusFilter}` : '';
      return (await apiClient.get<ApiResponse<PagedResponse<PayoutRequestItem>>>(`/admin/payouts?page=${page}&size=20${s}`)).data.data;
    },
  });

  const reviewMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      if (!reviewTarget) return;
      setMsg(null);
      await apiClient.post(`/admin/payouts/${reviewTarget.id}/review`, {
        status: reviewStatus,
        referenceCode: referenceCode.trim() || null,
        adminNotes: adminNotes.trim() || null,
      });
    },
    onSuccess: () => {
      setMsg('Payout status updated and organizer notified.');
      setReviewTarget(null);
      setReferenceCode('');
      setAdminNotes('');
      void queryClient.invalidateQueries({ queryKey: ['admin', 'payouts'] });
    },
    onError: (err) => setMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
            <Wallet className="h-6 w-6 text-indigo-600" /> Organizer Payout Settlement Queue
          </h1>
          <p className="text-sm text-slate-600">Approve, mark paid with bank/gateway references, or reject organizer withdrawals.</p>
        </div>
        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All Statuses</option>
          <option value="PENDING">Pending</option>
          <option value="APPROVED">Approved</option>
          <option value="PAID">Paid</option>
          <option value="REJECTED">Rejected</option>
        </select>
      </div>

      {msg && <p className="rounded-xl bg-slate-100 p-3 text-sm text-slate-800">{msg}</p>}

      {query.isLoading ? (
        <LoadingState label="Loading payout requests..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No payout requests found" description="Organizer settlement requests appear here for finance review." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Organizer</th>
                <th className="px-4 py-3">Method &amp; Account</th>
                <th className="px-4 py-3">Amount</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Requested</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((p) => (
                <tr key={p.id}>
                  <td className="px-4 py-3">
                    <p className="font-semibold text-slate-900">{p.organizerName}</p>
                    <p className="text-xs text-slate-500">{p.organizerEmail}</p>
                  </td>
                  <td className="px-4 py-3">
                    <p className="font-medium text-slate-800">{p.payoutMethod}</p>
                    <p className="max-w-xs truncate text-xs text-slate-500">{p.accountDetails}</p>
                  </td>
                  <td className="px-4 py-3 font-bold text-slate-900">{formatCurrency(p.amount, p.currency)}</td>
                  <td className="px-4 py-3"><StatusBadge status={p.status} /></td>
                  <td className="px-4 py-3 text-xs text-slate-500">{formatEventDate(p.createdAt)}</td>
                  <td className="px-4 py-3 text-right">
                    <button
                      type="button"
                      onClick={() => {
                        setReviewTarget(p);
                        setReviewStatus(p.status === 'PENDING' ? 'APPROVED' : 'PAID');
                        setReferenceCode(p.referenceCode || '');
                        setAdminNotes(p.adminNotes || '');
                      }}
                      className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                    >
                      <CheckCircle2 className="h-3.5 w-3.5" /> Process
                    </button>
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

      {reviewTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <form onSubmit={reviewMutation.mutate} className="w-full max-w-md space-y-4 rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold text-slate-900">Process Organizer Payout</h2>
              <button type="button" onClick={() => setReviewTarget(null)} className="rounded p-1 text-slate-400 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="rounded-xl bg-slate-50 p-3 text-xs text-slate-700">
              <p className="font-bold text-slate-900">{reviewTarget.organizerName} — {formatCurrency(reviewTarget.amount, reviewTarget.currency)}</p>
              <p>{reviewTarget.payoutMethod}: {reviewTarget.accountDetails}</p>
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-600">Decision</label>
              <select
                value={reviewStatus}
                onChange={(e) => setReviewStatus(e.target.value as PayoutStatus)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="APPROVED">Approve for Settlement</option>
                <option value="PAID">Mark Paid / Disbursed</option>
                <option value="REJECTED">Reject Request</option>
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-600">Bank / Transfer Reference Code</label>
              <input
                type="text"
                value={referenceCode}
                onChange={(e) => setReferenceCode(e.target.value)}
                placeholder="e.g. TXN-CHAPA-2026-991"
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-600">Settlement Notes</label>
              <textarea
                rows={3}
                value={adminNotes}
                onChange={(e) => setAdminNotes(e.target.value)}
                placeholder="Optional note visible to organizer..."
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setReviewTarget(null)} className="inline-flex items-center gap-1 rounded-xl border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700">
                <XCircle className="h-3.5 w-3.5" /> Cancel
              </button>
              <button type="submit" disabled={reviewMutation.isPending} className="inline-flex items-center gap-1 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700">
                <Check className="h-3.5 w-3.5" /> Save Decision
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
