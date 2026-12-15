import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, CheckinLog, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function CheckinHistoryPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const [page, setPage] = useState(0);

  const query = useQuery({
    queryKey: ['checkin', 'history', eventId, page],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<CheckinLog>>>(`/checkin/events/${eventId}/history?page=${page}&size=20`)).data.data,
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Check-In History</h1>
        <p className="text-sm text-slate-600">Immutable gate validation audit log for this event.</p>
      </div>

      {query.isLoading ? (
        <LoadingState label="Loading scan history..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No scans recorded yet" description="QR verification attempts will appear here." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Time</th>
                <th className="px-4 py-3">Ticket Serial</th>
                <th className="px-4 py-3">Staff</th>
                <th className="px-4 py-3">Result</th>
                <th className="px-4 py-3">Notes</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((log) => (
                <tr key={log.id}>
                  <td className="px-4 py-3 text-xs text-slate-600">{formatEventDate(log.scannedAt)}</td>
                  <td className="px-4 py-3 font-mono text-xs font-semibold">{log.ticketSerial || '—'}</td>
                  <td className="px-4 py-3 text-slate-800">{log.staffName}</td>
                  <td className="px-4 py-3"><StatusBadge status={log.result} /></td>
                  <td className="px-4 py-3 text-xs text-slate-500">{log.notes || '—'}</td>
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
