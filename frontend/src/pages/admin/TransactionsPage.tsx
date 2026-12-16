import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Download, RefreshCw } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, PagedResponse, Payment } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function TransactionsPage() {
  const [page, setPage] = useState(0);
  const [msg, setMsg] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'payments', page],
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<Payment>>>(`/admin/payments?page=${page}&size=20`)).data.data,
  });

  const reconcileMutation = useMutation({
    mutationFn: async (paymentReference: string) => {
      setMsg(null);
      await apiClient.post(`/admin/payments/${paymentReference}/reconcile`);
    },
    onSuccess: () => {
      setMsg('Payment reconciled with provider.');
      void queryClient.invalidateQueries({ queryKey: ['admin', 'payments'] });
    },
    onError: (err) => setMsg(getApiErrorMessage(err)),
  });

  const handleExportCsv = async () => {
    setMsg(null);
    try {
      const res = await apiClient.get<Blob>('/admin/payments/export', { responseType: 'blob' });
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'eventsphere-transactions.csv';
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setMsg(getApiErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Transactions</h1>
          <p className="text-sm text-slate-600">Monitor payment attempts, fees, refunds, and gateway reconciliation.</p>
        </div>
        <button
          type="button"
          onClick={() => void handleExportCsv()}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
        >
          <Download className="h-4 w-4" /> Export Ledger CSV
        </button>
      </div>

      {msg && <p className="rounded-lg bg-slate-100 p-3 text-sm text-slate-800">{msg}</p>}

      {query.isLoading ? (
        <LoadingState label="Loading transactions..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No transactions yet" description="Payment records will appear once bookings are paid." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Payment Ref</th>
                <th className="px-4 py-3">Provider</th>
                <th className="px-4 py-3">Amount</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Date</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((p) => (
                <tr key={p.id}>
                  <td className="px-4 py-3 font-mono text-xs font-semibold">{p.paymentReference}</td>
                  <td className="px-4 py-3 text-xs font-semibold">{p.provider}</td>
                  <td className="px-4 py-3 font-semibold">{formatCurrency(p.amount, p.currency)}</td>
                  <td className="px-4 py-3"><StatusBadge status={p.status} /></td>
                  <td className="px-4 py-3 text-xs text-slate-500">{formatEventDate(p.createdAt)}</td>
                  <td className="px-4 py-3 text-right">
                    {p.status === 'PENDING' && (
                      <button
                        type="button"
                        onClick={() => reconcileMutation.mutate(p.paymentReference)}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <RefreshCw className="h-3 w-3" /> Reconcile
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
