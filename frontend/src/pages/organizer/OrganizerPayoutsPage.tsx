import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Banknote, Building2, CheckCircle2, Globe, Wallet } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, OrganizerPayoutSummary, PayoutRequestItem } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

const PAYOUT_METHODS = [
  { value: 'TELEBIRR', label: 'Telebirr Merchant / Phone' },
  { value: 'CBE_BANK', label: 'Commercial Bank of Ethiopia (CBE)' },
  { value: 'CHAPA_BANK', label: 'Chapa Local Bank Settlement' },
  { value: 'MPESA', label: 'M-Pesa Mobile Money' },
  { value: 'SWIFT_IBAN', label: 'International Wire (SWIFT / IBAN)' },
  { value: 'WISE', label: 'Wise Multi-Currency Account' },
  { value: 'STRIPE_EXPRESS', label: 'Stripe Express Connected Account' },
  { value: 'PAYPAL', label: 'PayPal Business Payout' },
];

export function OrganizerPayoutsPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [amount, setAmount] = useState('');
  const [payoutMethod, setPayoutMethod] = useState('TELEBIRR');
  const [accountDetails, setAccountDetails] = useState('');
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const query = useQuery({
    queryKey: ['organizer', 'payouts', page],
    queryFn: async () =>
      (await apiClient.get<ApiResponse<OrganizerPayoutSummary>>(`/organizer/payouts?page=${page}&size=15`)).data.data,
  });

  const requestMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setMsg(null);
      return (
        await apiClient.post<ApiResponse<PayoutRequestItem>>('/organizer/payouts', {
          amount: Number(amount),
          payoutMethod,
          accountDetails: accountDetails.trim(),
        })
      ).data.data;
    },
    onSuccess: (created) => {
      setMsg({
        ok: true,
        text: `Payout request for ${formatCurrency(created.amount, created.currency)} submitted (${created.payoutMethod}).`,
      });
      setAmount('');
      setAccountDetails('');
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'payouts'] });
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const summary = query.data;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
          <Wallet className="h-6 w-6 text-indigo-600" /> Payouts &amp; Global Settlements
        </h1>
        <p className="text-sm text-slate-600">
          Withdraw net ticket sales across local Ethiopian rails (Telebirr, CBE, Chapa) and international transfers (SWIFT/IBAN, Wise, Stripe, PayPal).
        </p>
      </div>

      {msg && (
        <div
          className={`rounded-xl border p-3.5 text-sm ${
            msg.ok ? 'border-emerald-200 bg-emerald-50 text-emerald-800' : 'border-rose-200 bg-rose-50 text-rose-700'
          }`}
        >
          {msg.text}
        </div>
      )}

      {query.isLoading ? (
        <LoadingState label="Calculating settlement balance..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : summary ? (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Lifetime Net Earnings</p>
              <p className="mt-2 text-2xl font-extrabold text-slate-900">
                {formatCurrency(summary.netEarnings, summary.currency)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Pending / Approved</p>
              <p className="mt-2 text-2xl font-extrabold text-amber-600">
                {formatCurrency(summary.pendingOrApprovedPayouts, summary.currency)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Total Paid Out</p>
              <p className="mt-2 text-2xl font-extrabold text-slate-700">
                {formatCurrency(summary.paidPayouts, summary.currency)}
              </p>
            </div>
            <div className="rounded-2xl border border-emerald-200 bg-emerald-50/70 p-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-emerald-700">Available to Withdraw</p>
              <p className="mt-2 text-2xl font-extrabold text-emerald-700">
                {formatCurrency(summary.availableToWithdraw, summary.currency)}
              </p>
            </div>
          </div>

          <div className="grid gap-6 lg:grid-cols-3">
            <form onSubmit={requestMutation.mutate} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 lg:col-span-1">
              <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
                <Banknote className="h-5 w-5 text-indigo-600" /> Request Settlement Payout
              </h2>

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-600">Settlement Rail</label>
                <select
                  value={payoutMethod}
                  onChange={(e) => setPayoutMethod(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                >
                  {PAYOUT_METHODS.map((m) => (
                    <option key={m.value} value={m.value}>
                      {m.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-600">
                  Amount ({summary.currency})
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="1"
                  max={summary.availableToWithdraw}
                  required
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="100.00"
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-600">
                  Destination Account / IBAN / Wallet ID
                </label>
                <textarea
                  rows={3}
                  required
                  value={accountDetails}
                  onChange={(e) => setAccountDetails(e.target.value)}
                  placeholder="Account holder name, bank/IBAN, Telebirr mobile number, or Wise email..."
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <button
                type="submit"
                disabled={requestMutation.isPending || summary.availableToWithdraw < 1}
                className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                <CheckCircle2 className="h-4 w-4" />
                {requestMutation.isPending ? 'Submitting...' : 'Submit Payout Request'}
              </button>

              <p className="flex items-center gap-1.5 text-[11px] text-slate-500">
                <Globe className="h-3.5 w-3.5 text-indigo-500" />
                Multi-rail payouts reviewed by Finance within 1-2 business days.
              </p>
            </form>

            <div className="rounded-2xl border border-slate-200 bg-white p-6 lg:col-span-2">
              <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-slate-900">
                <Building2 className="h-5 w-5 text-indigo-600" /> Settlement History
              </h2>

              {summary.requests.content.length === 0 ? (
                <EmptyState
                  title="No payout requests yet"
                  description="Once attendees purchase paid tickets, your available net earnings can be withdrawn here."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                    <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
                      <tr>
                        <th className="px-3 py-2.5">Method &amp; Account</th>
                        <th className="px-3 py-2.5">Amount</th>
                        <th className="px-3 py-2.5">Status</th>
                        <th className="px-3 py-2.5">Reference / Notes</th>
                        <th className="px-3 py-2.5">Requested</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {summary.requests.content.map((p) => (
                        <tr key={p.id}>
                          <td className="px-3 py-3">
                            <p className="font-semibold text-slate-900">{p.payoutMethod}</p>
                            <p className="max-w-xs truncate text-xs text-slate-500">{p.accountDetails}</p>
                          </td>
                          <td className="px-3 py-3 font-bold text-slate-900">
                            {formatCurrency(p.amount, p.currency)}
                          </td>
                          <td className="px-3 py-3"><StatusBadge status={p.status} /></td>
                          <td className="px-3 py-3 text-xs text-slate-600">
                            {p.referenceCode && <span className="block font-mono font-semibold text-indigo-700">{p.referenceCode}</span>}
                            {p.adminNotes && <span className="text-slate-500">{p.adminNotes}</span>}
                          </td>
                          <td className="px-3 py-3 text-xs text-slate-500">{formatEventDate(p.createdAt)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                  <div className="pt-3">
                    <PaginationControls
                      page={summary.requests.page}
                      totalPages={summary.requests.totalPages}
                      onPageChange={setPage}
                    />
                  </div>
                </div>
              )}
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
