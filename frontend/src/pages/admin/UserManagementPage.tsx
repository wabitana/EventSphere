import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, Download, Edit2, Eye, EyeOff, KeyRound, Plus, Search, Trash2, Unlock, X } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, PagedResponse, UserRole, UserStatus, UserSummary } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, PaginationControls, StatusBadge } from '../../components/ui/Feedback';

export function UserManagementPage() {
  const [roleFilter, setRoleFilter] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [searchTerm, setSearchTerm] = useState('');
  const [page, setPage] = useState(0);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [cName, setCName] = useState('');
  const [cEmail, setCEmail] = useState('');
  const [cPhone, setCPhone] = useState('');
  const [cPassword, setCPassword] = useState('');
  const [showCPw, setShowCPw] = useState(false);
  const [cRole, setCRole] = useState<UserRole>('ATTENDEE');
  const [cOrgName, setCOrgName] = useState('');
  const [cVerified, setCVerified] = useState(true);

  const [editTarget, setEditTarget] = useState<UserSummary | null>(null);
  const [eName, setEName] = useState('');
  const [eEmail, setEEmail] = useState('');
  const [ePhone, setEPhone] = useState('');
  const [eRole, setERole] = useState<UserRole>('ATTENDEE');
  const [eStatus, setEStatus] = useState<UserStatus>('ACTIVE');
  const [eVerified, setEVerified] = useState(true);

  const [resetTarget, setResetTarget] = useState<UserSummary | null>(null);
  const [resetPasswordVal, setResetPasswordVal] = useState('');
  const [showResetPw, setShowResetPw] = useState(false);

  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: ['admin', 'users', roleFilter, statusFilter, searchTerm, page],
    queryFn: async () => {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (roleFilter) params.set('role', roleFilter);
      if (statusFilter) params.set('status', statusFilter);
      if (searchTerm.trim()) params.set('search', searchTerm.trim());
      return (await apiClient.get<ApiResponse<PagedResponse<UserSummary>>>(`/admin/users?${params.toString()}`)).data.data;
    },
  });

  const invalidate = () => void queryClient.invalidateQueries({ queryKey: ['admin', 'users'] });

  const createMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setMsg(null);
      await apiClient.post('/admin/users', {
        fullName: cName,
        email: cEmail,
        phone: cPhone || null,
        password: cPassword,
        role: cRole,
        activeAndVerified: cVerified,
        organizationName: cRole === 'ORGANIZER' ? cOrgName : null,
      });
    },
    onSuccess: () => {
      setShowCreateModal(false);
      setCName('');
      setCEmail('');
      setCPhone('');
      setCPassword('');
      setCOrgName('');
      setMsg({ ok: true, text: 'User created successfully.' });
      invalidate();
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const updateMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      if (!editTarget) return;
      setMsg(null);
      await apiClient.put(`/admin/users/${editTarget.id}`, {
        fullName: eName,
        email: eEmail,
        phone: ePhone || null,
        role: eRole,
        status: eStatus,
        emailVerified: eVerified,
      });
    },
    onSuccess: () => {
      setEditTarget(null);
      setMsg({ ok: true, text: 'User updated successfully.' });
      invalidate();
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const deleteMutation = useMutation({
    mutationFn: async (id: string) => {
      setMsg(null);
      await apiClient.delete(`/admin/users/${id}`);
    },
    onSuccess: () => {
      setMsg({ ok: true, text: 'User deleted.' });
      invalidate();
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const statusMutation = useMutation({
    mutationFn: async ({ id, status }: { id: string; status: UserStatus }) => {
      setMsg(null);
      await apiClient.patch(`/admin/users/${id}/status`, { status });
    },
    onSuccess: () => {
      setMsg({ ok: true, text: 'User status updated.' });
      invalidate();
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const verifyUnlockMutation = useMutation({
    mutationFn: async (id: string) => {
      setMsg(null);
      await apiClient.post(`/admin/users/${id}/verify-unlock`);
    },
    onSuccess: () => {
      setMsg({ ok: true, text: 'User verified and unlocked.' });
      invalidate();
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const resetPwMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      if (!resetTarget) return;
      setMsg(null);
      await apiClient.post(`/admin/users/${resetTarget.id}/reset-password`, { newPassword: resetPasswordVal });
    },
    onSuccess: () => {
      setResetTarget(null);
      setResetPasswordVal('');
      setMsg({ ok: true, text: 'User password reset and active sessions revoked.' });
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const bulkStatusMutation = useMutation({
    mutationFn: async (status: UserStatus) => {
      setMsg(null);
      await apiClient.post('/admin/users/bulk-status', { userIds: selectedIds, status });
    },
    onSuccess: () => {
      setSelectedIds([]);
      setMsg({ ok: true, text: 'Bulk status update applied.' });
      invalidate();
    },
    onError: (err) => setMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const handleExportCsv = async () => {
    try {
      const res = await apiClient.get<Blob>('/admin/users/export', { responseType: 'blob' });
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'eventsphere-users.csv';
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setMsg({ ok: false, text: getApiErrorMessage(err) });
    }
  };

  const openEdit = (u: UserSummary) => {
    setEditTarget(u);
    setEName(u.fullName);
    setEEmail(u.email);
    setEPhone(u.phone || '');
    setERole(u.role);
    setEStatus(u.status);
    setEVerified(u.emailVerified);
  };

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">User Management (Full CRUD)</h1>
          <p className="text-sm text-slate-600">Create, edit, delete, verify, reset passwords, bulk update, and export platform users.</p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => void handleExportCsv()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Download className="h-4 w-4" /> Export CSV
          </button>
          <button
            type="button"
            onClick={() => setShowCreateModal(true)}
            className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
          >
            <Plus className="h-4 w-4" /> Create User
          </button>
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <div className="relative min-w-60 flex-1">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            value={searchTerm}
            onChange={(e) => {
              setSearchTerm(e.target.value);
              setPage(0);
            }}
            placeholder="Search by full name or email..."
            className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm"
          />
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
        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">All Statuses</option>
          {(['ACTIVE', 'SUSPENDED', 'PENDING_VERIFICATION'] as UserStatus[]).map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </select>
      </div>

      {selectedIds.length > 0 && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2.5 text-xs">
          <span className="font-semibold text-indigo-900">{selectedIds.length} user(s) selected</span>
          <div className="flex gap-2">
            <button type="button" onClick={() => bulkStatusMutation.mutate('ACTIVE')} className="rounded-lg bg-emerald-600 px-3 py-1 font-semibold text-white">
              Bulk Activate
            </button>
            <button type="button" onClick={() => bulkStatusMutation.mutate('SUSPENDED')} className="rounded-lg bg-rose-600 px-3 py-1 font-semibold text-white">
              Bulk Suspend
            </button>
          </div>
        </div>
      )}

      {msg && (
        <div className={`rounded-xl border p-3 text-sm ${msg.ok ? 'border-emerald-200 bg-emerald-50 text-emerald-800' : 'border-rose-200 bg-rose-50 text-rose-700'}`}>
          {msg.text}
        </div>
      )}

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
                <th className="px-3 py-3 w-8" />
                <th className="px-4 py-3">User</th>
                <th className="px-4 py-3">Role</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Verified</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {query.data.content.map((u) => (
                <tr key={u.id}>
                  <td className="px-3 py-3">
                    <input type="checkbox" checked={selectedIds.includes(u.id)} onChange={() => toggleSelect(u.id)} />
                  </td>
                  <td className="px-4 py-3">
                    <p className="font-semibold text-slate-900">{u.fullName}</p>
                    <p className="text-xs text-slate-500">{u.email}</p>
                  </td>
                  <td className="px-4 py-3 text-xs font-semibold text-slate-700">{u.role}</td>
                  <td className="px-4 py-3"><StatusBadge status={u.status} /></td>
                  <td className="px-4 py-3 text-xs">{u.emailVerified ? <CheckCircle2 className="h-4 w-4 text-emerald-600" /> : 'No'}</td>
                  <td className="px-4 py-3 text-right">
                    <div className="inline-flex flex-wrap justify-end gap-1.5">
                      <button type="button" onClick={() => openEdit(u)} title="Edit user" className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50">
                        <Edit2 className="h-3.5 w-3.5" />
                      </button>
                      <button type="button" onClick={() => setResetTarget(u)} title="Reset password" className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50">
                        <KeyRound className="h-3.5 w-3.5" />
                      </button>
                      {(!u.emailVerified || u.status !== 'ACTIVE') && (
                        <button type="button" onClick={() => verifyUnlockMutation.mutate(u.id)} title="Verify & unlock" className="rounded-lg border border-emerald-200 p-1.5 text-emerald-700 hover:bg-emerald-50">
                          <Unlock className="h-3.5 w-3.5" />
                        </button>
                      )}
                      {u.status === 'ACTIVE' ? (
                        <button type="button" onClick={() => statusMutation.mutate({ id: u.id, status: 'SUSPENDED' })} className="rounded-lg border border-amber-300 px-2 py-1 text-xs font-semibold text-amber-800 hover:bg-amber-50">
                          Suspend
                        </button>
                      ) : (
                        <button type="button" onClick={() => statusMutation.mutate({ id: u.id, status: 'ACTIVE' })} className="rounded-lg border border-emerald-300 px-2 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50">
                          Activate
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => {
                          if (window.confirm(`Delete user ${u.email}?`)) deleteMutation.mutate(u.id);
                        }}
                        title="Delete user"
                        className="rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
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

      {showCreateModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={(e) => createMutation.mutate(e)} className="w-full max-w-md space-y-3 rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold text-slate-900">Create New User</h2>
              <button type="button" onClick={() => setShowCreateModal(false)}><X className="h-5 w-5 text-slate-400" /></button>
            </div>
            <input required placeholder="Full Name" value={cName} onChange={(e) => setCName(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <input type="email" required placeholder="Email Address" value={cEmail} onChange={(e) => setCEmail(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <input placeholder="Phone (optional)" value={cPhone} onChange={(e) => setCPhone(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <div className="relative">
              <input type={showCPw ? 'text' : 'password'} required minLength={8} placeholder="Password (min 8 chars)" value={cPassword} onChange={(e) => setCPassword(e.target.value)} className="w-full rounded-lg border border-slate-300 py-2 pl-3 pr-9 text-sm" />
              <button type="button" onClick={() => setShowCPw((v) => !v)} className="absolute inset-y-0 right-0 flex items-center px-2.5 text-slate-400">
                {showCPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
            <select value={cRole} onChange={(e) => setCRole(e.target.value as UserRole)} className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
              {(['ATTENDEE', 'ORGANIZER', 'EVENT_STAFF', 'SUPER_ADMIN'] as UserRole[]).map((r) => (
                <option key={r} value={r}>{r}</option>
              ))}
            </select>
            {cRole === 'ORGANIZER' && (
              <input placeholder="Organization Name" value={cOrgName} onChange={(e) => setCOrgName(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            )}
            <label className="flex items-center gap-2 text-xs font-medium text-slate-700">
              <input type="checkbox" checked={cVerified} onChange={(e) => setCVerified(e.target.checked)} />
              <span>Activate &amp; mark email verified immediately</span>
            </label>
            <button type="submit" disabled={createMutation.isPending} className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white">Create User</button>
          </form>
        </div>
      )}

      {editTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={(e) => updateMutation.mutate(e)} className="w-full max-w-md space-y-3 rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold text-slate-900">Edit User</h2>
              <button type="button" onClick={() => setEditTarget(null)}><X className="h-5 w-5 text-slate-400" /></button>
            </div>
            <input required value={eName} onChange={(e) => setEName(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <input type="email" required value={eEmail} onChange={(e) => setEEmail(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <input placeholder="Phone" value={ePhone} onChange={(e) => setEPhone(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <div className="grid grid-cols-2 gap-2">
              <select value={eRole} onChange={(e) => setERole(e.target.value as UserRole)} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                {(['ATTENDEE', 'ORGANIZER', 'EVENT_STAFF', 'SUPER_ADMIN'] as UserRole[]).map((r) => (
                  <option key={r} value={r}>{r}</option>
                ))}
              </select>
              <select value={eStatus} onChange={(e) => setEStatus(e.target.value as UserStatus)} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                {(['ACTIVE', 'SUSPENDED', 'PENDING_VERIFICATION'] as UserStatus[]).map((s) => (
                  <option key={s} value={s}>{s}</option>
                ))}
              </select>
            </div>
            <label className="flex items-center gap-2 text-xs font-medium text-slate-700">
              <input type="checkbox" checked={eVerified} onChange={(e) => setEVerified(e.target.checked)} />
              <span>Email verified</span>
            </label>
            <button type="submit" disabled={updateMutation.isPending} className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white">Save User Changes</button>
          </form>
        </div>
      )}

      {resetTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={(e) => resetPwMutation.mutate(e)} className="w-full max-w-md space-y-3 rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold text-slate-900">Reset Password ({resetTarget.email})</h2>
              <button type="button" onClick={() => setResetTarget(null)}><X className="h-5 w-5 text-slate-400" /></button>
            </div>
            <div className="relative">
              <input type={showResetPw ? 'text' : 'password'} required minLength={8} placeholder="New Password (min 8 chars)" value={resetPasswordVal} onChange={(e) => setResetPasswordVal(e.target.value)} className="w-full rounded-lg border border-slate-300 py-2 pl-3 pr-9 text-sm" />
              <button type="button" onClick={() => setShowResetPw((v) => !v)} className="absolute inset-y-0 right-0 flex items-center px-2.5 text-slate-400">
                {showResetPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
            <button type="submit" disabled={resetPwMutation.isPending} className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white">Reset Password</button>
          </form>
        </div>
      )}
    </div>
  );
}
