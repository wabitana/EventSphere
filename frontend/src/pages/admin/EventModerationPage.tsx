import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, Download, Star, Trash2, X, XCircle } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, EventStatus, EventSummary, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function EventModerationPage() {
  const [statusFilter, setStatusFilter] = useState<string>('PENDING_APPROVAL');
  const [page, setPage] = useState(0);
  const [errMsg, setErrMsg] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'events', statusFilter, page],
    queryFn: async () => {
      const statusParam = statusFilter ? `&status=${statusFilter}` : '';
      return (await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>(`/admin/events?page=${page}&size=15${statusParam}`)).data.data;
    },
  });

  const approveMutation = useMutation({
    mutationFn: async (id: string) => {
      setErrMsg(null);
      await apiClient.post(`/admin/events/${id}/approve?publishImmediately=true`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'events'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const rejectMutation = useMutation({
    mutationFn: async (id: string) => {
      setErrMsg(null);
      await apiClient.post(`/admin/events/${id}/reject`, { reason: 'Event details require revision' });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'events'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const featureMutation = useMutation({
    mutationFn: async ({ id, featured }: { id: string; featured: boolean }) => {
      setErrMsg(null);
      await apiClient.patch(`/admin/events/${id}/featured`, { featured });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'events'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const cancelMutation = useMutation({
    mutationFn: async (id: string) => {
      setErrMsg(null);
      await apiClient.post(`/admin/events/${id}/cancel`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'events'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: async (id: string) => {
      setErrMsg(null);
      await apiClient.delete(`/admin/events/${id}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'events'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const handleExportCsv = async () => {
    try {
      const res = await apiClient.get<Blob>('/admin/events/export', { responseType: 'blob' });
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'eventsphere-events.csv';
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setErrMsg(getApiErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Event Moderation</h1>
          <p className="text-sm text-slate-600">Approve submitted events and curate featured listings.</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => void handleExportCsv()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Download className="h-3.5 w-3.5" /> Export CSV
          </button>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">All Statuses</option>
            {(['PENDING_APPROVAL', 'PUBLISHED', 'DRAFT', 'REJECTED', 'CANCELLED'] as EventStatus[]).map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
        </div>
      </div>

      {errMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errMsg}</div>}

      {query.isLoading ? (
        <LoadingState label="Loading events..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No events to moderate" description="No events match the selected moderation filter." />
      ) : (
        <div className="space-y-3">
          {query.data.content.map((ev) => (
            <div key={ev.id} className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5">
              <div>
                <div className="flex items-center gap-2">
                  <h2 className="text-base font-bold text-slate-900">{ev.title}</h2>
                  <StatusBadge status={ev.status} />
                </div>
                <p className="mt-1 text-xs text-slate-500">
                  By {ev.organizerName} &middot; {formatEventDate(ev.startAt, ev.timezone)} &middot; {ev.venue.city}
                </p>
              </div>

              <div className="flex flex-wrap gap-2">
                {ev.status === 'PENDING_APPROVAL' && (
                  <>
                    <button
                      type="button"
                      onClick={() => approveMutation.mutate(ev.id)}
                      className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white"
                    >
                      <Check className="h-3.5 w-3.5" /> Approve &amp; Publish
                    </button>
                    <button
                      type="button"
                      onClick={() => rejectMutation.mutate(ev.id)}
                      className="inline-flex items-center gap-1 rounded-lg border border-rose-300 px-3 py-1.5 text-xs font-semibold text-rose-700"
                    >
                      <X className="h-3.5 w-3.5" /> Reject
                    </button>
                  </>
                )}
                {ev.status === 'PUBLISHED' && (
                  <>
                    <button
                      type="button"
                      onClick={() => featureMutation.mutate({ id: ev.id, featured: !ev.featured })}
                      className={`inline-flex items-center gap-1 rounded-lg px-3 py-1.5 text-xs font-semibold ${
                        ev.featured
                          ? 'bg-amber-400 text-slate-950'
                          : 'border border-slate-300 text-slate-700 hover:bg-slate-50'
                      }`}
                    >
                      <Star className="h-3.5 w-3.5" /> {ev.featured ? 'Featured' : 'Feature'}
                    </button>
                    <button
                      type="button"
                      onClick={() => cancelMutation.mutate(ev.id)}
                      className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                    >
                      <XCircle className="h-3.5 w-3.5" /> Cancel
                    </button>
                  </>
                )}
                {ev.status !== 'PUBLISHED' && (
                  <button
                    type="button"
                    onClick={() => {
                      if (window.confirm(`Delete event "${ev.title}"?`)) deleteMutation.mutate(ev.id);
                    }}
                    className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                  >
                    <Trash2 className="h-3.5 w-3.5" /> Delete
                  </button>
                )}
              </div>
            </div>
          ))}
          <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
