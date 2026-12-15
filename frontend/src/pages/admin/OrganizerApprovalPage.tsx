import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, X } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, OrganizerApprovalStatus, OrganizerProfile, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function OrganizerApprovalPage() {
  const [statusFilter, setStatusFilter] = useState<string>('PENDING');
  const [page, setPage] = useState(0);
  const [errMsg, setErrMsg] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'organizers', statusFilter, page],
    queryFn: async () => {
      const statusParam = statusFilter ? `&status=${statusFilter}` : '';
      return (await apiClient.get<ApiResponse<PagedResponse<OrganizerProfile>>>(`/admin/organizers?page=${page}&size=15${statusParam}`)).data.data;
    },
  });

  const approveMutation = useMutation({
    mutationFn: async (profileId: string) => {
      setErrMsg(null);
      await apiClient.post(`/admin/organizers/${profileId}/approve`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'organizers'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const rejectMutation = useMutation({
    mutationFn: async (profileId: string) => {
      setErrMsg(null);
      await apiClient.post(`/admin/organizers/${profileId}/reject`, {
        reason: 'Application did not meet verification criteria',
      });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'organizers'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Organizer Approvals</h1>
          <p className="text-sm text-slate-600">Review organization profiles before granting publishing rights.</p>
        </div>
        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All</option>
          {(['PENDING', 'APPROVED', 'REJECTED'] as OrganizerApprovalStatus[]).map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </select>
      </div>

      {errMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errMsg}</div>}

      {query.isLoading ? (
        <LoadingState label="Loading organizer profiles..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No organizer applications" description="No profiles match the selected status." />
      ) : (
        <div className="space-y-3">
          {query.data.content.map((p) => (
            <div key={p.id} className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5">
              <div>
                <div className="flex items-center gap-2">
                  <h2 className="text-base font-bold text-slate-900">{p.organizationName}</h2>
                  <StatusBadge status={p.approvalStatus} />
                </div>
                <p className="mt-1 text-xs text-slate-500">
                  {p.userFullName} ({p.userEmail}) {p.websiteUrl ? `· ${p.websiteUrl}` : ''}
                </p>
                {p.bio && <p className="mt-1.5 text-sm text-slate-600">{p.bio}</p>}
              </div>

              {p.approvalStatus === 'PENDING' && (
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => approveMutation.mutate(p.id)}
                    className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                  >
                    <Check className="h-3.5 w-3.5" /> Approve
                  </button>
                  <button
                    type="button"
                    onClick={() => rejectMutation.mutate(p.id)}
                    className="inline-flex items-center gap-1 rounded-lg border border-rose-300 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                  >
                    <X className="h-3.5 w-3.5" /> Reject
                  </button>
                </div>
              )}
            </div>
          ))}
          <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
