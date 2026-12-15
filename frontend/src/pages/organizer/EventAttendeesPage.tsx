import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, IssuedTicket, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function EventAttendeesPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const [page, setPage] = useState(0);

  const query = useQuery({
    queryKey: ['organizer', 'attendees', eventId, page],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<IssuedTicket>>>(`/organizer/events/${eventId}/attendees?page=${page}&size=20`)).data.data,
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Event Attendees</h1>
        <p className="text-sm text-slate-600">All issued digital tickets and check-in statuses for this event.</p>
      </div>

      {query.isLoading ? (
        <LoadingState label="Loading attendees..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No issued tickets yet" description="Confirmed attendees will appear here." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Ticket Serial</th>
                <th className="px-4 py-3">Attendee</th>
                <th className="px-4 py-3">Tier</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Checked In</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((t) => (
                <tr key={t.id}>
                  <td className="px-4 py-3 font-mono text-xs font-semibold">{t.ticketSerial}</td>
                  <td className="px-4 py-3 font-medium text-slate-900">{t.attendeeName}</td>
                  <td className="px-4 py-3 text-slate-600">{t.ticketTypeName}</td>
                  <td className="px-4 py-3"><StatusBadge status={t.status} /></td>
                  <td className="px-4 py-3 text-xs text-slate-500">
                    {t.checkedInAt ? formatEventDate(t.checkedInAt, t.eventTimezone) : '—'}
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
