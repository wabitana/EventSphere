import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { FileCheck2, Search } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, AuditLogItem, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function AuditLogsPage() {
  const [page, setPage] = useState(0);
  const [q, setQ] = useState('');
  const [actionFilter, setActionFilter] = useState('');

  const query = useQuery({
    queryKey: ['admin', 'audit-logs', actionFilter, q, page],
    queryFn: async () => {
      const params = new URLSearchParams({ page: String(page), size: '25' });
      if (actionFilter) params.set('action', actionFilter);
      if (q.trim()) params.set('q', q.trim());
      return (await apiClient.get<ApiResponse<PagedResponse<AuditLogItem>>>(`/admin/audit-logs?${params.toString()}`)).data.data;
    },
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
            <FileCheck2 className="h-6 w-6 text-indigo-600" /> Enterprise Audit Trail
          </h1>
          <p className="text-sm text-slate-600">Immutable compliance record of financial payouts, organizer configurations, and platform actions.</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={q}
              onChange={(e) => {
                setQ(e.target.value);
                setPage(0);
              }}
              placeholder="Search actor or summary..."
              className="rounded-xl border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm"
            />
          </div>
          <select
            value={actionFilter}
            onChange={(e) => {
              setActionFilter(e.target.value);
              setPage(0);
            }}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">All Actions</option>
            <option value="PAYOUT_REQUESTED">Payout Requested</option>
            <option value="PAYOUT_APPROVED">Payout Approved</option>
            <option value="PAYOUT_PAID">Payout Paid</option>
            <option value="PAYOUT_REJECTED">Payout Rejected</option>
            <option value="EVENT_ENTERPRISE_META_UPDATED">Event Settings Updated</option>
          </select>
        </div>
      </div>

      {query.isLoading ? (
        <LoadingState label="Loading audit trail..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No audit events recorded" description="Platform actions such as payout settlements and configuration updates appear here." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">Timestamp</th>
                <th className="px-4 py-3">Actor</th>
                <th className="px-4 py-3">Action</th>
                <th className="px-4 py-3">Resource</th>
                <th className="px-4 py-3">Summary</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((log) => (
                <tr key={log.id}>
                  <td className="px-4 py-3 text-xs text-slate-500">{formatEventDate(log.createdAt)}</td>
                  <td className="px-4 py-3">
                    <p className="font-semibold text-slate-900">{log.actorEmail}</p>
                    <p className="text-[11px] text-slate-500">{log.actorRole}</p>
                  </td>
                  <td className="px-4 py-3"><StatusBadge status={log.action} /></td>
                  <td className="px-4 py-3 font-mono text-xs text-slate-600">{log.resourceType}</td>
                  <td className="px-4 py-3 text-xs text-slate-700">{log.summary}</td>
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
