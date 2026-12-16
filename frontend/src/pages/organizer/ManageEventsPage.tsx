import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Copy, PlusCircle, QrCode } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, EventSummary, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function ManageEventsPage() {
  const [page, setPage] = useState(0);
  const [actionError, setActionError] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['organizer', 'events', page],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>(`/organizer/events?page=${page}&size=10`);
      return res.data.data;
    },
  });

  const actionMutation = useMutation({
    mutationFn: async ({ method, path }: { method: 'post' | 'delete'; path: string }) => {
      setActionError(null);
      if (method === 'delete') {
        await apiClient.delete(path);
      } else {
        await apiClient.post(path);
      }
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['organizer', 'events'] }),
    onError: (err) => setActionError(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Manage Events</h1>
          <p className="text-sm text-slate-600">Submit drafts for approval, publish approved events, and manage operations.</p>
        </div>
        <Link
          to="/organizer/events/new"
          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
        >
          <PlusCircle className="h-4 w-4" /> New Event
        </Link>
      </div>

      {actionError && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{actionError}</div>}

      {query.isLoading ? (
        <LoadingState label="Loading your events..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No events yet" description="Create your first event to start configuring tickets." />
      ) : (
        <div className="space-y-4">
          {query.data.content.map((ev) => (
            <div key={ev.id} className="rounded-2xl border border-slate-200 bg-white p-5">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2">
                    <h2 className="text-lg font-bold text-slate-900">{ev.title}</h2>
                    <StatusBadge status={ev.status} />
                  </div>
                  <p className="mt-1 text-xs text-slate-500">
                    {formatEventDate(ev.startAt, ev.timezone)} &middot; {ev.venue.name}, {ev.venue.city}
                  </p>
                </div>

                <div className="flex flex-wrap gap-2">
                  {(ev.status === 'DRAFT' || ev.status === 'REJECTED') && (
                    <button
                      type="button"
                      onClick={() => actionMutation.mutate({ method: 'post', path: `/organizer/events/${ev.id}/submit` })}
                      className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                    >
                      Submit for Approval
                    </button>
                  )}
                  {ev.adminApproved && ev.status !== 'PUBLISHED' && ev.status !== 'CANCELLED' && (
                    <button
                      type="button"
                      onClick={() => actionMutation.mutate({ method: 'post', path: `/organizer/events/${ev.id}/publish` })}
                      className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                    >
                      Publish
                    </button>
                  )}
                  {ev.status === 'DRAFT' && (
                    <button
                      type="button"
                      onClick={() => actionMutation.mutate({ method: 'delete', path: `/organizer/events/${ev.id}` })}
                      className="rounded-lg border border-rose-300 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                    >
                      Delete Draft
                    </button>
                  )}
                  {(ev.status === 'PUBLISHED' || ev.status === 'PENDING_APPROVAL') && (
                    <button
                      type="button"
                      onClick={() => actionMutation.mutate({ method: 'post', path: `/organizer/events/${ev.id}/cancel` })}
                      className="rounded-lg border border-rose-300 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                    >
                      Cancel Event
                    </button>
                  )}
                </div>
              </div>

              <div className="mt-4 flex flex-wrap gap-2 border-t border-slate-100 pt-3 text-xs font-semibold">
                <Link to={`/organizer/events/${ev.id}/edit`} className="rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200">
                  Edit Event
                </Link>
                <Link to={`/organizer/events/${ev.id}/attendance`} className="inline-flex items-center gap-1 rounded-lg bg-indigo-50 px-3 py-1.5 text-indigo-700 hover:bg-indigo-100">
                  <QrCode className="h-3.5 w-3.5" /> QR Attendance &amp; Scan
                </Link>
                <Link to={`/organizer/events/${ev.id}/tickets`} className="rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200">
                  Ticket Tiers
                </Link>
                <Link to={`/organizer/events/${ev.id}/extras`} className="rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200">
                  Promos, Agenda &amp; FAQs
                </Link>
                <Link to={`/organizer/events/${ev.id}/bookings`} className="rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200">
                  Bookings
                </Link>
                <Link to={`/organizer/events/${ev.id}/attendees`} className="rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200">
                  Attendees
                </Link>
                <Link to={`/organizer/events/${ev.id}/staff`} className="rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200">
                  Staff Management
                </Link>
                <Link to={`/organizer/events/${ev.id}/finance`} className="rounded-lg bg-emerald-50 px-3 py-1.5 text-emerald-700 hover:bg-emerald-100">
                  Budget &amp; Profit
                </Link>
                <Link to={`/organizer/notifications?eventId=${ev.id}`} className="rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200">
                  Email Attendees
                </Link>
                <button
                  type="button"
                  onClick={() => actionMutation.mutate({ method: 'post', path: `/organizer/events/${ev.id}/clone` })}
                  className="inline-flex items-center gap-1 rounded-lg bg-slate-100 px-3 py-1.5 text-slate-700 hover:bg-slate-200"
                >
                  <Copy className="h-3.5 w-3.5" /> Clone Draft
                </button>
              </div>
            </div>
          ))}
          <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
