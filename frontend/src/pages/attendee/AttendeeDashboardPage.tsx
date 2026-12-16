import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Award, Bookmark, CalendarCheck2, Clock, QrCode, Receipt, Ticket, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatShortDate } from '../../lib/format';
import type {
  ApiResponse,
  BookingSummary,
  IssuedTicket,
  OrganizerFollowStats,
  PagedResponse,
  WaitlistEntry,
} from '../../types/api';
import { ErrorState, LoadingState, StatCard, StatusBadge } from '../../components/ui/Feedback';

export function AttendeeDashboardPage() {
  const bookingsQuery = useQuery({
    queryKey: ['bookings', 'me', 0],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<BookingSummary>>>('/bookings/me?size=5');
      return res.data.data;
    },
  });

  const ticketsQuery = useQuery({
    queryKey: ['tickets', 'me', 0],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<IssuedTicket>>>('/tickets/me?size=5');
      return res.data.data;
    },
  });

  const followingQuery = useQuery({
    queryKey: ['follows', 'me'],
    queryFn: async () => (await apiClient.get<ApiResponse<OrganizerFollowStats[]>>('/follows/me')).data.data,
  });

  const waitlistQuery = useQuery({
    queryKey: ['waitlist', 'me'],
    queryFn: async () => (await apiClient.get<ApiResponse<WaitlistEntry[]>>('/waitlist/me')).data.data,
  });

  if (bookingsQuery.isLoading || ticketsQuery.isLoading) {
    return <LoadingState label="Loading your dashboard..." />;
  }
  if (bookingsQuery.isError) {
    return <ErrorState message={getApiErrorMessage(bookingsQuery.error)} />;
  }
  if (ticketsQuery.isError) {
    return <ErrorState message={getApiErrorMessage(ticketsQuery.error)} />;
  }

  const bookings = bookingsQuery.data;
  const tickets = ticketsQuery.data;
  const validTickets = tickets?.content.filter((t) => t.status === 'VALID').length ?? 0;
  const totalBookings = bookings?.totalElements ?? 0;
  const tierName =
    totalBookings >= 10 ? 'Event Ambassador' : totalBookings >= 5 ? 'VIP Insider' : totalBookings >= 2 ? 'Regular Explorer' : 'Member';

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-bold text-slate-900">Attendee Dashboard</h1>
            <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-amber-900">
              <Award className="h-3.5 w-3.5" /> {tierName}
            </span>
          </div>
          <p className="text-sm text-slate-600">Track your reservations, active QR tickets, and upcoming events.</p>
        </div>
        <Link
          to="/events"
          className="rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
        >
          Discover Events
        </Link>
      </div>

      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard
          label="Total Bookings"
          value={bookings?.totalElements ?? 0}
          icon={<Receipt className="h-5 w-5" />}
        />
        <StatCard
          label="Issued Tickets"
          value={tickets?.totalElements ?? 0}
          icon={<Ticket className="h-5 w-5" />}
        />
        <StatCard
          label="Active Valid Passes"
          value={validTickets}
          sublabel="Shown from latest page"
          icon={<QrCode className="h-5 w-5" />}
        />
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex items-center justify-between">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <CalendarCheck2 className="h-5 w-5 text-indigo-600" />
            Recent Bookings
          </h2>
          <Link to="/attendee/bookings" className="text-sm font-semibold text-indigo-600">
            View all &rarr;
          </Link>
        </div>
        <div className="mt-4 divide-y divide-slate-100">
          {bookings && bookings.content.length > 0 ? (
            bookings.content.map((b) => (
              <div key={b.id} className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
                <div>
                  <p className="font-semibold text-slate-900">{b.eventTitle}</p>
                  <p className="text-xs text-slate-500">
                    Ref: <span className="font-mono">{b.bookingReference}</span> &middot;{' '}
                    {formatShortDate(b.eventStartAt)}
                  </p>
                </div>
                <div className="flex items-center gap-3">
                  <span className="font-semibold text-slate-900">{formatCurrency(b.grossAmount, b.currency)}</span>
                  <StatusBadge status={b.status} />
                </div>
              </div>
            ))
          ) : (
            <p className="py-6 text-center text-sm text-slate-500">No bookings yet.</p>
          )}
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-6">
          <div className="flex items-center justify-between">
            <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
              <Users className="h-5 w-5 text-indigo-600" /> Followed Organizers ({followingQuery.data?.length ?? 0})
            </h2>
            <Link to="/attendee/saved" className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600">
              <Bookmark className="h-3.5 w-3.5" /> Saved Events
            </Link>
          </div>
          {!followingQuery.data?.length ? (
            <p className="mt-3 text-xs text-slate-500">Follow organizers on event pages to receive new event drop alerts.</p>
          ) : (
            <div className="mt-3 divide-y divide-slate-100 text-sm">
              {followingQuery.data.map((f) => (
                <div key={f.organizerId} className="flex items-center justify-between py-2.5">
                  <Link to={`/organizers/${f.organizerId}`} className="font-semibold text-indigo-700 hover:underline">
                    {f.organizerName}
                  </Link>
                  <span className="text-xs text-slate-500">{f.followersCount} followers</span>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <Clock className="h-5 w-5 text-indigo-600" /> Active Waitlists ({waitlistQuery.data?.length ?? 0})
          </h2>
          {!waitlistQuery.data?.length ? (
            <p className="mt-3 text-xs text-slate-500">Waitlisted ticket tiers will appear here when you join a sold-out tier.</p>
          ) : (
            <div className="mt-3 divide-y divide-slate-100 text-sm">
              {waitlistQuery.data.map((w) => (
                <div key={w.id} className="flex items-center justify-between py-2.5">
                  <Link to={`/events/${w.eventId}`} className="font-semibold text-slate-900 hover:text-indigo-600">
                    {w.eventTitle} ({w.ticketTypeName})
                  </Link>
                  <StatusBadge status={w.notifiedAt ? 'CONFIRMED' : 'PENDING'} />
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
