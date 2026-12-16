import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { BarChart3, CalendarDays, DollarSign, PlusCircle, Ticket, Users } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency } from '../../lib/format';
import type { ApiResponse, EventSummary, OrganizerAnalytics, PagedResponse } from '../../types/api';
import { ErrorState, LoadingState, StatCard, StatusBadge } from '../../components/ui/Feedback';

export function OrganizerDashboardPage() {
  const { user } = useAuth();

  const eventsQuery = useQuery({
    queryKey: ['organizer', 'events', 0],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>('/organizer/events?size=5');
      return res.data.data;
    },
  });

  const analyticsQuery = useQuery({
    queryKey: ['analytics', 'organizer'],
    retry: false,
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<OrganizerAnalytics>>('/analytics/organizer');
      return res.data.data;
    },
  });

  if (eventsQuery.isLoading) return <LoadingState label="Loading organizer dashboard..." />;
  if (eventsQuery.isError) return <ErrorState message={getApiErrorMessage(eventsQuery.error)} />;

  const stats = analyticsQuery.data;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Organizer Dashboard</h1>
          <p className="text-sm text-slate-600">Manage your events, ticket tiers, staff, and live revenue.</p>
        </div>
        <Link
          to="/organizer/events/new"
          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
        >
          <PlusCircle className="h-4 w-4" /> Create Event
        </Link>
      </div>

      {user?.organizerApprovalStatus && user.organizerApprovalStatus !== 'APPROVED' && (
        <div className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-900">
          Organizer approval status: <strong>{user.organizerApprovalStatus}</strong>. Event creation and publishing
          require Super Admin approval.
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard
          label="Published Events"
          value={stats?.publishedEventsCount ?? eventsQuery.data?.content.filter((e) => e.status === 'PUBLISHED').length ?? 0}
          icon={<CalendarDays className="h-5 w-5" />}
        />
        <StatCard
          label="Tickets Sold"
          value={stats?.totalTicketsSold ?? 0}
          icon={<Ticket className="h-5 w-5" />}
        />
        <StatCard
          label="Check-In Rate"
          value={stats ? `${stats.checkInRatePercent.toFixed(1)}%` : '0.0%'}
          sublabel={stats ? `${stats.totalCheckedIn} checked in` : undefined}
          icon={<Users className="h-5 w-5" />}
        />
        <StatCard
          label="Net Revenue"
          value={stats ? formatCurrency(stats.netRevenueAmount, stats.currency) : formatCurrency(0, 'ETB')}
          sublabel={stats ? `Gross: ${formatCurrency(stats.grossSalesAmount, stats.currency)}` : undefined}
          icon={<DollarSign className="h-5 w-5" />}
        />
      </div>

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Link to="/organizer/events/new" className="rounded-xl border border-slate-200 bg-white p-4 text-sm hover:border-indigo-300">
          <p className="font-bold text-slate-900">Launch New Event</p>
          <p className="mt-0.5 text-xs text-slate-500">In-person, Virtual &amp; Hybrid formats.</p>
        </Link>
        <Link to="/organizer/payouts" className="rounded-xl border border-slate-200 bg-white p-4 text-sm hover:border-indigo-300">
          <p className="font-bold text-slate-900">Payouts &amp; Settlements</p>
          <p className="mt-0.5 text-xs text-slate-500">Withdraw net ticket revenue worldwide.</p>
        </Link>
        <Link to="/organizer/messages" className="rounded-xl border border-slate-200 bg-white p-4 text-sm hover:border-indigo-300">
          <p className="font-bold text-slate-900">Direct Chat Inbox</p>
          <p className="mt-0.5 text-xs text-slate-500">Reply to attendees &amp; event staff live.</p>
        </Link>
        <Link to="/organizer/notifications" className="rounded-xl border border-slate-200 bg-white p-4 text-sm hover:border-indigo-300">
          <p className="font-bold text-slate-900">Batch Email Broadcasts</p>
          <p className="mt-0.5 text-xs text-slate-500">Email tiers, waitlists, or attendees.</p>
        </Link>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex items-center justify-between">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <BarChart3 className="h-5 w-5 text-indigo-600" /> Recent Events
          </h2>
          <Link to="/organizer/events" className="text-sm font-semibold text-indigo-600">
            Manage all &rarr;
          </Link>
        </div>

        <div className="mt-4 divide-y divide-slate-100">
          {eventsQuery.data && eventsQuery.data.content.length > 0 ? (
            eventsQuery.data.content.map((ev) => (
              <div key={ev.id} className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
                <div>
                  <p className="font-semibold text-slate-900">{ev.title}</p>
                  <p className="text-xs text-slate-500">
                    {ev.venue.name} &middot; {ev.totalCapacity} capacity
                  </p>
                </div>
                <div className="flex items-center gap-3">
                  <StatusBadge status={ev.status} />
                  <Link
                    to={`/organizer/events/${ev.id}/tickets`}
                    className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Tickets
                  </Link>
                </div>
              </div>
            ))
          ) : (
            <p className="py-6 text-center text-sm text-slate-500">No events created yet.</p>
          )}
        </div>
      </div>
    </div>
  );
}
