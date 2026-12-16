import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Activity, CalendarDays, CreditCard, ShieldCheck, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { AdminAnalytics, ApiResponse, PlatformActivityItem } from '../../types/api';
import { ErrorState, LoadingState, StatCard, StatusBadge } from '../../components/ui/Feedback';

export function AdminDashboardPage() {
  const query = useQuery({
    queryKey: ['analytics', 'admin'],
    retry: false,
    queryFn: async () => (await apiClient.get<ApiResponse<AdminAnalytics>>('/analytics/admin')).data.data,
  });

  const activityQuery = useQuery({
    queryKey: ['admin', 'activity'],
    retry: false,
    queryFn: async () => (await apiClient.get<ApiResponse<PlatformActivityItem[]>>('/admin/activity')).data.data,
  });

  if (query.isLoading) return <LoadingState label="Loading platform analytics..." />;
  if (query.isError) return <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />;

  const a = query.data;

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Platform Dashboard</h1>
        <p className="text-sm text-slate-600">Real-time administrative overview of users, events, and payments.</p>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard
          label="Total Users"
          value={a?.totalUsers ?? 0}
          sublabel={`${a?.totalOrganizers ?? 0} organizers · ${a?.totalAttendees ?? 0} attendees`}
          icon={<Users className="h-5 w-5" />}
        />
        <StatCard
          label="Total Events"
          value={a?.totalEvents ?? 0}
          sublabel={`${a?.publishedEvents ?? 0} published`}
          icon={<CalendarDays className="h-5 w-5" />}
        />
        <StatCard
          label="Transactions"
          value={a?.totalTransactions ?? 0}
          sublabel={`Gross: ${formatCurrency(a?.grossPlatformVolume ?? 0, a?.currency || 'ETB')}`}
          icon={<CreditCard className="h-5 w-5" />}
        />
        <StatCard
          label="Platform Fee Revenue"
          value={formatCurrency(a?.platformFeeRevenue ?? 0, a?.currency || 'ETB')}
          sublabel={`Refunded: ${formatCurrency(a?.totalRefunded ?? 0, a?.currency || 'ETB')}`}
          icon={<ShieldCheck className="h-5 w-5" />}
        />
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Link to="/admin/organizers" className="rounded-xl border border-slate-200 bg-white p-5 hover:border-indigo-300">
          <p className="font-bold text-slate-900">Organizer Approvals</p>
          <p className="mt-1 text-xs text-slate-500">Review pending organizer applications.</p>
        </Link>
        <Link to="/admin/events" className="rounded-xl border border-slate-200 bg-white p-5 hover:border-indigo-300">
          <p className="font-bold text-slate-900">Event Moderation</p>
          <p className="mt-1 text-xs text-slate-500">Approve, reject, or feature submitted events.</p>
        </Link>
        <Link to="/admin/transactions" className="rounded-xl border border-slate-200 bg-white p-5 hover:border-indigo-300">
          <p className="font-bold text-slate-900">Transactions</p>
          <p className="mt-1 text-xs text-slate-500">Inspect payment logs and reconcile gateways.</p>
        </Link>
        <Link to="/admin/payouts" className="rounded-xl border border-slate-200 bg-white p-5 hover:border-indigo-300">
          <p className="font-bold text-slate-900">Organizer Payouts</p>
          <p className="mt-1 text-xs text-slate-500">Settle &amp; disburse organizer withdrawals.</p>
        </Link>
        <Link to="/admin/audit-logs" className="rounded-xl border border-slate-200 bg-white p-5 hover:border-indigo-300">
          <p className="font-bold text-slate-900">Enterprise Audit Trail</p>
          <p className="mt-1 text-xs text-slate-500">Inspect immutable system &amp; finance actions.</p>
        </Link>
        <Link to="/admin/settings" className="rounded-xl border border-slate-200 bg-white p-5 hover:border-indigo-300">
          <p className="font-bold text-slate-900">System Settings</p>
          <p className="mt-1 text-xs text-slate-500">Configure platform fees and reservation TTL.</p>
        </Link>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <Activity className="h-4 w-4 text-indigo-600" /> Live Platform Activity Stream
        </h2>
        {!activityQuery.data?.length ? (
          <p className="mt-3 text-xs text-slate-500">Recent bookings, QR check-in scans, and events will appear here.</p>
        ) : (
          <div className="mt-4 divide-y divide-slate-100 text-xs">
            {activityQuery.data.map((item, idx) => (
              <div key={`${item.category}-${idx}`} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
                <div className="flex items-center gap-2.5">
                  <StatusBadge status={item.category} />
                  <div>
                    <p className="font-semibold text-slate-900">{item.title}</p>
                    <p className="text-slate-500">{item.detail}</p>
                  </div>
                </div>
                <span className="text-slate-400">{formatEventDate(item.timestamp)}</span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
