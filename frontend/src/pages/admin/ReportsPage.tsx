import { useQuery } from '@tanstack/react-query';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency } from '../../lib/format';
import type { AdminAnalytics, ApiResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatCard } from '../../components/ui/Feedback';

export function ReportsPage() {
  const query = useQuery({
    queryKey: ['analytics', 'admin'],
    queryFn: async () => (await apiClient.get<ApiResponse<AdminAnalytics>>('/analytics/admin')).data.data,
  });

  if (query.isLoading) return <LoadingState label="Generating platform reports..." />;
  if (query.isError) return <ErrorState message={getApiErrorMessage(query.error)} />;
  if (!query.data) return <EmptyState title="No report data" description="Analytics data is unavailable." />;

  const a = query.data;

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Platform Reports</h1>
        <p className="text-sm text-slate-600">Revenue breakdown and popular category performance across EventSphere.</p>
      </div>

      <div className="grid gap-4 sm:grid-cols-4">
        <StatCard label="Gross Volume" value={formatCurrency(a.grossPlatformVolume, a.currency)} />
        <StatCard label="Platform Fees" value={formatCurrency(a.platformFeeRevenue, a.currency)} />
        <StatCard label="Refunded" value={formatCurrency(a.totalRefunded, a.currency)} />
        <StatCard label="Net Volume" value={formatCurrency(a.netPlatformVolume, a.currency)} />
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="mb-4 text-base font-bold text-slate-900">Popular Categories</h2>
        {a.popularCategories.length === 0 ? (
          <p className="text-sm text-slate-500">No category metrics yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-2.5">Category</th>
                  <th className="px-4 py-2.5">Events</th>
                  <th className="px-4 py-2.5">Tickets Sold</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {a.popularCategories.map((c) => (
                  <tr key={c.categoryId}>
                    <td className="px-4 py-2.5 font-semibold text-slate-900">{c.categoryName}</td>
                    <td className="px-4 py-2.5">{c.eventCount}</td>
                    <td className="px-4 py-2.5 font-semibold">{c.ticketsSold}</td>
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
