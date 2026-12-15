import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, PagedResponse, UserRole, UserStatus, UserSummary } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function UserManagementPage() {
  const [roleFilter, setRoleFilter] = useState<string>('');
  const [page, setPage] = useState(0);
  const [errMsg, setErrMsg] = useState<string | null>(null);
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'users', roleFilter, page],
    queryFn: async () => {
      const roleParam = roleFilter ? `&role=${roleFilter}` : '';
      return (await apiClient.get<ApiResponse<PagedResponse<UserSummary>>>(`/admin/users?page=${page}&size=20${roleParam}`)).data.data;
    },
  });

  const statusMutation = useMutation({
    mutationFn: async ({ id, status }: { id: string; status: UserStatus }) => {
      setErrMsg(null);
      await apiClient.patch(`/admin/users/${id}/status`, { status });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'users'] }),
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">User Management</h1>
          <p className="text-sm text-slate-600">Inspect platform accounts and activate or suspend access.</p>
        </div>
        <select
          value={roleFilter}
          onChange={(e) => {
            setRoleFilter(e.target.value);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All Roles</option>
          {(['ATTENDEE', 'ORGANIZER', 'EVENT_STAFF', 'SUPER_ADMIN'] as UserRole[]).map((r) => (
            <option key={r} value={r}>{r}</option>
          ))}
        </select>
      </div>

      {errMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errMsg}</div>}

      {query.isLoading ? (
        <LoadingState label="Loading users..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState title="No users found" description="No accounts match the selected filter." />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
              <tr>
                <th className="px-4 py-3">User</th>
                <th className="px-4 py-3">Role</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((u) => (
                <tr key={u.id}>
                  <td className="px-4 py-3">
                    <p className="font-semibold text-slate-900">{u.fullName}</p>
                    <p className="text-xs text-slate-500">{u.email}</p>
                  </td>
                  <td className="px-4 py-3 text-xs font-semibold text-slate-700">{u.role}</td>
                  <td className="px-4 py-3"><StatusBadge status={u.status} /></td>
                  <td className="px-4 py-3 text-right">
                    {u.status === 'ACTIVE' ? (
                      <button
                        type="button"
                        onClick={() => statusMutation.mutate({ id: u.id, status: 'SUSPENDED' })}
                        className="rounded-lg border border-rose-300 px-3 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                      >
                        Suspend
                      </button>
                    ) : u.status === 'SUSPENDED' ? (
                      <button
                        type="button"
                        onClick={() => statusMutation.mutate({ id: u.id, status: 'ACTIVE' })}
                        className="rounded-lg border border-emerald-300 px-3 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
                      >
                        Activate
                      </button>
                    ) : null}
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
    </div>
  );
}
