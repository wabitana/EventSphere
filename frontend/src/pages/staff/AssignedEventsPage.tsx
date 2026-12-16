import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { History, MessageCircle, QrCode } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, EventSummary } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';
import { QuickChatDrawer, type QuickChatTarget } from '../../components/chat/QuickChatDrawer';

export function AssignedEventsPage() {
  const [chatTarget, setChatTarget] = useState<QuickChatTarget | null>(null);
  const query = useQuery({
    queryKey: ['checkin', 'assigned-events'],
    queryFn: async () => (await apiClient.get<ApiResponse<EventSummary[]>>('/checkin/assigned-events')).data.data,
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Assigned Events</h1>
        <p className="text-sm text-slate-600">Select an assigned event to launch the gate QR scanner or view check-in logs.</p>
      </div>

      {query.isLoading ? (
        <LoadingState label="Loading assigned events..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : !query.data || query.data.length === 0 ? (
        <EmptyState
          title="No events assigned"
          description="Ask an event organizer to assign your account to an event."
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">
          {query.data.map((ev) => (
            <div key={ev.id} className="rounded-2xl border border-slate-200 bg-white p-5">
              <div className="flex items-start justify-between gap-2">
                <h2 className="text-base font-bold text-slate-900">{ev.title}</h2>
                <StatusBadge status={ev.status} />
              </div>
              <p className="mt-1 text-xs text-slate-500">
                {formatEventDate(ev.startAt, ev.timezone)} &middot; {ev.venue.name}
              </p>
              <div className="mt-4 flex flex-wrap gap-2">
                <Link
                  to={`/staff/events/${ev.id}/scanner`}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
                >
                  <QrCode className="h-3.5 w-3.5" /> Open QR Scanner
                </Link>
                <Link
                  to={`/staff/events/${ev.id}/history`}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <History className="h-3.5 w-3.5" /> History
                </Link>
                <button
                  type="button"
                  onClick={() =>
                    setChatTarget({
                      organizerId: ev.organizerId,
                      recipientName: ev.organizerName,
                      recipientRoleLabel: 'Organizer',
                      eventId: ev.id,
                      subject: ev.title,
                    })
                  }
                  className="inline-flex items-center gap-1.5 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  <MessageCircle className="h-3.5 w-3.5" /> Chat Organizer
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      <QuickChatDrawer target={chatTarget} onClose={() => setChatTarget(null)} />
    </div>
  );
}
