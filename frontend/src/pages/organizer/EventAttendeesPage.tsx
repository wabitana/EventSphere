import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Mail, MessageCircle, QrCode, Search } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, IssuedTicket, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';
import { QuickChatDrawer, type QuickChatTarget } from '../../components/chat/QuickChatDrawer';

export function EventAttendeesPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [actionMsg, setActionMsg] = useState<string | null>(null);
  const [chatTarget, setChatTarget] = useState<QuickChatTarget | null>(null);

  const query = useQuery({
    queryKey: ['organizer', 'attendees', eventId, page],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<IssuedTicket>>>(`/organizer/events/${eventId}/attendees?page=${page}&size=20`)).data.data,
  });

  const resendMutation = useMutation({
    mutationFn: async (ticketId: string) => {
      setActionMsg(null);
      await apiClient.post(`/tickets/${ticketId}/organizer-resend`);
    },
    onSuccess: () => setActionMsg('Digital ticket pass emailed to attendee.'),
    onError: (err) => setActionMsg(getApiErrorMessage(err)),
  });

  const filtered = (query.data?.content ?? []).filter((t) => {
    const q = search.trim().toLowerCase();
    if (!q) return true;
    return (
      t.attendeeName.toLowerCase().includes(q) ||
      t.bookingReference.toLowerCase().includes(q) ||
      t.ticketSerial.toLowerCase().includes(q) ||
      t.ticketTypeName.toLowerCase().includes(q)
    );
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Event Attendees</h1>
          <p className="text-sm text-slate-600">All issued digital tickets, check-in statuses, and quick pass re-delivery.</p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search name, email, serial..."
              className="rounded-xl border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm"
            />
          </div>
          <Link
            to={`/organizer/events/${eventId}/attendance`}
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            <QrCode className="h-4 w-4" /> Scan QR &amp; Generate Attendance
          </Link>
        </div>
      </div>

      {actionMsg && <p className="rounded-xl bg-slate-100 p-3 text-sm text-slate-800">{actionMsg}</p>}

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
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {filtered.map((t) => (
                <tr key={t.id}>
                  <td className="px-4 py-3 font-mono text-xs font-semibold">{t.ticketSerial}</td>
                  <td className="px-4 py-3">
                    <p className="font-medium text-slate-900">{t.attendeeName}</p>
                    <p className="font-mono text-xs text-slate-500">Booking {t.bookingReference}</p>
                  </td>
                  <td className="px-4 py-3 text-slate-600">{t.ticketTypeName}</td>
                  <td className="px-4 py-3"><StatusBadge status={t.status} /></td>
                  <td className="px-4 py-3 text-xs text-slate-500">
                    {t.checkedInAt ? formatEventDate(t.checkedInAt, t.eventTimezone) : '—'}
                  </td>
                  <td className="px-4 py-3 text-right">
                    <div className="flex justify-end gap-2">
                      <button
                        type="button"
                        onClick={() =>
                          setChatTarget({
                            targetUserId: t.attendeeId,
                            recipientName: t.attendeeName,
                            recipientRoleLabel: 'Attendee',
                            eventId,
                            subject: `Ticket ${t.ticketSerial}`,
                          })
                        }
                        className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                      >
                        <MessageCircle className="h-3.5 w-3.5" /> Chat
                      </button>
                      <button
                        type="button"
                        disabled={resendMutation.isPending}
                        onClick={() => resendMutation.mutate(t.id)}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <Mail className="h-3.5 w-3.5" /> Resend Pass
                      </button>
                    </div>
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

      <QuickChatDrawer target={chatTarget} onClose={() => setChatTarget(null)} />
    </div>
  );
}
