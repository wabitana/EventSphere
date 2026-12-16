import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckSquare, Mail, Send, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type {
  ApiResponse,
  BroadcastMessage,
  EventSummary,
  IssuedTicket,
  PagedResponse,
  TicketType,
} from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';

type OrganizerTargetMode =
  | 'EVENT_ATTENDEES'
  | 'EVENT_TIER'
  | 'EVENT_WAITLIST'
  | 'EVENT_STAFF'
  | 'USER_IDS'
  | 'USER';

export function OrganizerNotificationsPage() {
  const [searchParams] = useSearchParams();
  const initialEventId = searchParams.get('eventId') ?? '';
  const [targetMode, setTargetMode] = useState<OrganizerTargetMode>('EVENT_ATTENDEES');
  const [eventId, setEventId] = useState(initialEventId);
  const [ticketTypeId, setTicketTypeId] = useState('');
  const [recipientEmail, setRecipientEmail] = useState('');
  const [selectedUserIds, setSelectedUserIds] = useState<string[]>([]);
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [feedback, setFeedback] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);
  const queryClient = useQueryClient();

  const eventsQuery = useQuery({
    queryKey: ['organizer', 'events', 'for-broadcast'],
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>('/organizer/events?size=100')).data.data,
  });

  useEffect(() => {
    if (!eventId && eventsQuery.data?.content.length) {
      setEventId(eventsQuery.data.content[0].id);
    }
  }, [eventId, eventsQuery.data]);

  const tiersQuery = useQuery({
    queryKey: ['organizer', 'event-tiers', eventId],
    enabled: Boolean(eventId) && targetMode === 'EVENT_TIER',
    queryFn: async () =>
      (await apiClient.get<ApiResponse<TicketType[]>>(`/events/${eventId}/ticket-types`)).data.data,
  });

  const attendeesQuery = useQuery({
    queryKey: ['organizer', 'event-attendees-for-mail', eventId],
    enabled: Boolean(eventId) && targetMode === 'USER_IDS',
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<IssuedTicket>>>(`/organizer/events/${eventId}/attendees?size=200`)).data.data.content,
  });

  const historyQuery = useQuery({
    queryKey: ['organizer', 'notifications', 'history'],
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<BroadcastMessage>>>('/organizer/notifications/history?size=20')).data.data,
  });

  const uniqueAttendees = Array.from(
    new Map(
      (attendeesQuery.data ?? []).map((t) => [
        t.attendeeId,
        { userId: t.attendeeId, name: t.attendeeName, bookingRef: t.bookingReference, tier: t.ticketTypeName },
      ])
    ).values()
  );

  const sendMutation = useMutation({
    mutationFn: async () => {
      setFeedback(null);
      return (
        await apiClient.post<ApiResponse<BroadcastMessage>>('/organizer/notifications/send', {
          targetMode,
          eventId: eventId || null,
          ticketTypeId: targetMode === 'EVENT_TIER' ? ticketTypeId || null : null,
          recipientEmail: targetMode === 'USER' ? recipientEmail.trim() : null,
          recipientUserIds: targetMode === 'USER_IDS' ? selectedUserIds : null,
          subject: subject.trim(),
          body: body.trim(),
        })
      ).data.data;
    },
    onSuccess: (res) => {
      setFeedback({
        type: 'ok',
        text: `Dispatched "${res.subject}" to ${res.recipientCount} recipient(s) (${res.emailedCount} email(s) queued).`,
      });
      setSubject('');
      setBody('');
      if (targetMode === 'USER_IDS') {
        setSelectedUserIds([]);
      }
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'notifications', 'history'] });
    },
    onError: (err) => setFeedback({ type: 'err', text: getApiErrorMessage(err) }),
  });

  const toggleUser = (userId: string) => {
    setSelectedUserIds((prev) =>
      prev.includes(userId) ? prev.filter((id) => id !== userId) : [...prev, userId]
    );
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Organizer Email &amp; Notification Center</h1>
        <p className="text-sm text-slate-600">
          Send direct individual messages or batch email broadcasts to confirmed attendees, specific ticket tiers, waitlist members, or event staff.
        </p>
      </div>

      {feedback && (
        <div
          className={`rounded-xl border p-3 text-sm ${
            feedback.type === 'ok'
              ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
              : 'border-rose-200 bg-rose-50 text-rose-700'
          }`}
        >
          {feedback.text}
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-5">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            sendMutation.mutate();
          }}
          className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-3"
        >
          <div className="flex items-center gap-2 text-base font-bold text-slate-900">
            <Mail className="h-5 w-5 text-indigo-600" />
            Compose Organization Message
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                Audience Mode
              </label>
              <select
                value={targetMode}
                onChange={(e) => {
                  setTargetMode(e.target.value as OrganizerTargetMode);
                  setSelectedUserIds([]);
                }}
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="EVENT_ATTENDEES">All Confirmed Event Attendees (Batch)</option>
                <option value="EVENT_TIER">Specific Ticket Tier Holders (Batch)</option>
                <option value="EVENT_WAITLIST">Event Waitlist Subscribers (Batch)</option>
                <option value="EVENT_STAFF">Assigned Event Staff (Batch)</option>
                <option value="USER_IDS">Select Multiple Attendees Manually (Batch)</option>
                <option value="USER">Single Recipient by Email (Individual)</option>
              </select>
            </div>

            {targetMode !== 'USER' ? (
              <div>
                <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                  Target Event
                </label>
                <select
                  value={eventId}
                  onChange={(e) => {
                    setEventId(e.target.value);
                    setTicketTypeId('');
                    setSelectedUserIds([]);
                  }}
                  required
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                >
                  <option value="">Select an event...</option>
                  {eventsQuery.data?.content.map((ev) => (
                    <option key={ev.id} value={ev.id}>
                      {ev.title}
                    </option>
                  ))}
                </select>
              </div>
            ) : (
              <div>
                <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                  Recipient Email
                </label>
                <input
                  type="email"
                  required
                  value={recipientEmail}
                  onChange={(e) => setRecipientEmail(e.target.value)}
                  placeholder="attendee@example.com"
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            )}
          </div>

          {targetMode === 'EVENT_TIER' && (
            <div>
              <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                Ticket Tier
              </label>
              <select
                value={ticketTypeId}
                onChange={(e) => setTicketTypeId(e.target.value)}
                required
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="">Select ticket tier...</option>
                {tiersQuery.data?.map((tier) => (
                  <option key={tier.id} value={tier.id}>
                    {tier.name} ({tier.soldQuantity} sold)
                  </option>
                ))}
              </select>
            </div>
          )}

          {targetMode === 'USER_IDS' && (
            <div className="rounded-xl border border-slate-200 bg-slate-50 p-3">
              <div className="mb-2 flex items-center justify-between">
                <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-700">
                  <CheckSquare className="h-3.5 w-3.5 text-indigo-600" />
                  Select Attendees ({selectedUserIds.length} selected)
                </span>
                {uniqueAttendees.length > 0 && (
                  <div className="flex gap-2 text-xs font-semibold">
                    <button
                      type="button"
                      onClick={() => setSelectedUserIds(uniqueAttendees.map((a) => a.userId))}
                      className="text-indigo-600 hover:underline"
                    >
                      Select All
                    </button>
                    <button
                      type="button"
                      onClick={() => setSelectedUserIds([])}
                      className="text-slate-500 hover:underline"
                    >
                      Clear
                    </button>
                  </div>
                )}
              </div>
              {attendeesQuery.isLoading ? (
                <p className="text-xs text-slate-500">Loading event attendees...</p>
              ) : uniqueAttendees.length === 0 ? (
                <p className="text-xs text-slate-500">No ticketed attendees found for this event yet.</p>
              ) : (
                <div className="max-h-44 space-y-1.5 overflow-y-auto pr-1">
                  {uniqueAttendees.map((a) => (
                    <label
                      key={a.userId}
                      className="flex cursor-pointer items-center justify-between rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs"
                    >
                      <span className="flex items-center gap-2">
                        <input
                          type="checkbox"
                          checked={selectedUserIds.includes(a.userId)}
                          onChange={() => toggleUser(a.userId)}
                          className="h-3.5 w-3.5 rounded border-slate-300 text-indigo-600"
                        />
                        <span className="font-semibold text-slate-800">{a.name}</span>
                        <span className="font-mono text-slate-500">({a.bookingRef})</span>
                      </span>
                      <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-medium text-slate-600">
                        {a.tier}
                      </span>
                    </label>
                  ))}
                </div>
              )}
            </div>
          )}

          <div>
            <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Email &amp; Notification Subject
            </label>
            <input
              type="text"
              required
              maxLength={200}
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              placeholder="Important update regarding check-in doors & schedule"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
              Message Body
            </label>
            <textarea
              required
              rows={6}
              maxLength={10000}
              value={body}
              onChange={(e) => setBody(e.target.value)}
              placeholder="Write your announcement, schedule reminder, or instructions here..."
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <button
            type="submit"
            disabled={sendMutation.isPending}
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
          >
            <Send className="h-4 w-4" />
            {sendMutation.isPending ? 'Sending...' : 'Send Notification & Email'}
          </button>
        </form>

        <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-2">
          <div className="flex items-center justify-between">
            <h2 className="inline-flex items-center gap-2 text-base font-bold text-slate-900">
              <Users className="h-5 w-5 text-indigo-600" />
              Sent Dispatch History
            </h2>
          </div>

          {historyQuery.isLoading ? (
            <LoadingState label="Loading sent messages..." />
          ) : historyQuery.isError ? (
            <ErrorState message={getApiErrorMessage(historyQuery.error)} />
          ) : !historyQuery.data || historyQuery.data.content.length === 0 ? (
            <EmptyState
              title="No dispatches yet"
              description="Messages you send to attendees, tiers, waitlist, or staff will appear here."
            />
          ) : (
            <div className="space-y-3">
              {historyQuery.data.content.map((item) => (
                <div key={item.id} className="rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 text-xs">
                  <div className="flex items-start justify-between gap-2">
                    <p className="font-bold text-slate-900">{item.subject}</p>
                    <StatusBadge status={item.targetMode} />
                  </div>
                  <p className="mt-1 text-slate-600">{item.targetSummary}</p>
                  <p className="mt-1.5 line-clamp-2 text-slate-700">{item.body}</p>
                  <div className="mt-2 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
                    <span>
                      {item.recipientCount} recipient(s) · {item.emailedCount} emailed
                    </span>
                    <span>{formatEventDate(item.createdAt)}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
