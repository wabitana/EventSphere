import { useState, type FormEvent } from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, Trash2 } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency } from '../../lib/format';
import type { ApiResponse, TicketCategoryType, TicketType } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';

export function TicketManagementPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const queryClient = useQueryClient();

  const [categoryType, setCategoryType] = useState<TicketCategoryType>('REGULAR');
  const [name, setName] = useState('');
  const [price, setPrice] = useState('500');
  const [totalQuantity, setTotalQuantity] = useState(100);
  const [maxPerOrder, setMaxPerOrder] = useState(5);
  const [saleStartAt, setSaleStartAt] = useState('');
  const [saleEndAt, setSaleEndAt] = useState('');
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['organizer', 'tickets', eventId],
    enabled: Boolean(eventId),
    queryFn: async () => (await apiClient.get<ApiResponse<TicketType[]>>(`/organizer/events/${eventId}/tickets`)).data.data,
  });

  const createMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/tickets`, {
        categoryType,
        name,
        price: categoryType === 'FREE' ? 0 : Number(price),
        totalQuantity: Number(totalQuantity),
        maxPerOrder: Number(maxPerOrder),
        saleStartAt: new Date(saleStartAt).toISOString(),
        saleEndAt: new Date(saleEndAt).toISOString(),
      });
    },
    onSuccess: () => {
      setName('');
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'tickets', eventId] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const toggleMutation = useMutation({
    mutationFn: async ({ ticketId, active }: { ticketId: string; active: boolean }) => {
      await apiClient.patch(`/organizer/events/${eventId}/tickets/${ticketId}/status`, { active });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['organizer', 'tickets', eventId] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: async (ticketId: string) => {
      await apiClient.delete(`/organizer/events/${eventId}/tickets/${ticketId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['organizer', 'tickets', eventId] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Ticket Management</h1>
        <p className="text-sm text-slate-600">Configure ticket tiers, sale windows, and inventory caps.</p>
      </div>

      {errMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errMsg}</div>}

      <form onSubmit={(e) => createMutation.mutate(e)} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <Plus className="h-4 w-4 text-indigo-600" /> Add Ticket Tier
        </h2>

        <div className="grid gap-3 sm:grid-cols-3">
          <div>
            <label className="block text-xs font-semibold text-slate-600">Tier Category</label>
            <select value={categoryType} onChange={(e) => setCategoryType(e.target.value as TicketCategoryType)} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
              {(['REGULAR', 'VIP', 'EARLY_BIRD', 'STUDENT', 'FREE'] as const).map((t) => (
                <option key={t} value={t}>{t}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-600">Ticket Name</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. Early Bird" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-600">Price</label>
            <input type="number" step="0.01" min={0} disabled={categoryType === 'FREE'} value={categoryType === 'FREE' ? '0' : price} onChange={(e) => setPrice(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100" />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-600">Total Quantity</label>
            <input type="number" min={1} required value={totalQuantity} onChange={(e) => setTotalQuantity(Number(e.target.value))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-600">Max Per Order</label>
            <input type="number" min={1} required value={maxPerOrder} onChange={(e) => setMaxPerOrder(Number(e.target.value))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="block text-xs font-semibold text-slate-600">Sale Start</label>
              <input type="datetime-local" required value={saleStartAt} onChange={(e) => setSaleStartAt(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-2 py-2 text-xs" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">Sale End</label>
              <input type="datetime-local" required value={saleEndAt} onChange={(e) => setSaleEndAt(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-2 py-2 text-xs" />
            </div>
          </div>
        </div>

        <button type="submit" disabled={createMutation.isPending} className="rounded-xl bg-indigo-600 px-5 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
          {createMutation.isPending ? 'Creating...' : 'Create Ticket Tier'}
        </button>
      </form>

      {query.isLoading ? (
        <LoadingState label="Loading ticket types..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.length === 0 ? (
        <EmptyState title="No ticket tiers yet" description="Add at least one ticket type above." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Name</th>
                <th className="px-4 py-3">Price</th>
                <th className="px-4 py-3">Inventory</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.map((t) => (
                <tr key={t.id}>
                  <td className="px-4 py-3 font-semibold text-slate-900">
                    {t.name} <span className="ml-1 text-xs font-normal text-slate-500">({t.categoryType})</span>
                  </td>
                  <td className="px-4 py-3 font-semibold">{formatCurrency(t.price, t.currency)}</td>
                  <td className="px-4 py-3 text-xs text-slate-600">
                    {t.availableQuantity} avail / {t.soldQuantity} sold / {t.totalQuantity} total
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge status={t.active ? 'ACTIVE' : 'SUSPENDED'} />
                  </td>
                  <td className="px-4 py-3 text-right">
                    <div className="flex justify-end gap-2">
                      <button
                        type="button"
                        onClick={() => toggleMutation.mutate({ ticketId: t.id, active: !t.active })}
                        className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700"
                      >
                        {t.active ? 'Deactivate' : 'Activate'}
                      </button>
                      {t.soldQuantity === 0 && (
                        <button
                          type="button"
                          onClick={() => deleteMutation.mutate(t.id)}
                          className="rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50"
                          title="Delete tier"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
