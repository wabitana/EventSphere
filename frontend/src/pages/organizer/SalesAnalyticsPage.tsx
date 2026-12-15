import { useQuery } from '@tanstack/react-query';
import { BarChart3, CheckCircle2, DollarSign, Ticket } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency } from '../../lib/format';
import type { ApiResponse, OrganizerAnalytics } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatCard } from '../../components/ui/Feedback';

export function SalesAnalyticsPage() {
  const query = useQuery({
    queryKey: ['analytics', 'organizer'],
    queryFn: async () => (await apiClient.get<ApiResponse<OrganizerAnalytics>>('/analytics/organizer')).data.data,
  });

  if (query.isLoading) return <LoadingState label="Calculating analytics..." />;
  if (query.isError) return <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />;
  if (!query.data) return <EmptyState title="No analytics available" description="Publish events to see sales data." />;

  const a = query.data;

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Sales &amp; Attendance Analytics</h1>
        <p className="text-sm text-slate-600">Server-computed gross sales, platform fees, refunds, and net revenue.</p>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Gross Ticket Sales" value={formatCurrency(a.grossSalesAmount, a.currency)} icon={<DollarSign className="h-5 w-5" />} />
        <StatCard label="Platform Fees" value={formatCurrency(a.platformFeesAmount, a.currency)} sublabel={`Refunded: ${formatCurrency(a.refundedAmount, a.currency)}`} icon={<BarChart3 className="h-5 w-5" />} />
        <StatCard label="Net Revenue" value={formatCurrency(a.netRevenueAmount, a.currency)} icon={<DollarSign className="h-5 w-5" />} />
        <StatCard label="Tickets Sold / Checked In" value={`${a.totalTicketsSold} / ${a.totalCheckedIn}`} sublabel={`${a.checkInRatePercent.toFixed(1)}% check-in rate`} icon={<CheckCircle2 className="h-5 w-5" />} />
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="mb-4 text-base font-bold text-slate-900">Event Performance</h2>
        {a.eventPerformance.length === 0 ? (
          <p className="text-sm text-slate-500">No event performance data yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-2.5">Event</th>
                  <th className="px-4 py-2.5">Tickets Sold</th>
                  <th className="px-4 py-2.5">Checked In</th>
                  <th className="px-4 py-2.5">Gross Sales</th>
                  <th className="px-4 py-2.5">Net Revenue</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {a.eventPerformance.map((ep) => (
                  <tr key={ep.eventId}>
                    <td className="px-4 py-2.5 font-semibold text-slate-900">{ep.eventTitle}</td>
                    <td className="px-4 py-2.5">{ep.ticketsSold}</td>
                    <td className="px-4 py-2.5">{ep.checkedIn}</td>
                    <td className="px-4 py-2.5">{formatCurrency(ep.grossSales, a.currency)}</td>
                    <td className="px-4 py-2.5 font-semibold text-emerald-700">{formatCurrency(ep.netRevenue, a.currency)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-slate-900">
          <Ticket className="h-4 w-4 text-indigo-600" /> Ticket Type Performance
        </h2>
        {a.ticketTypePerformance.length === 0 ? (
          <p className="text-sm text-slate-500">No ticket tier data yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-2.5">Tier</th>
                  <th className="px-4 py-2.5">Event</th>
                  <th className="px-4 py-2.5">Sold / Total</th>
                  <th className="px-4 py-2.5">Gross Sales</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {a.ticketTypePerformance.map((tp, idx) => (
                  <tr key={idx}>
                    <td className="px-4 py-2.5 font-semibold text-slate-900">{tp.ticketTypeName}</td>
                    <td className="px-4 py-2.5 text-slate-600">{tp.eventTitle}</td>
                    <td className="px-4 py-2.5">{tp.soldQuantity} / {tp.totalQuantity}</td>
                    <td className="px-4 py-2.5 font-semibold">{formatCurrency(tp.grossSales, a.currency)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
