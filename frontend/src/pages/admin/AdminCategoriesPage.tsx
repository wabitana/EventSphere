import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Edit2, Plus, Trash2, X } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, Category } from '../../types/api';
import { ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';

export function AdminCategoriesPage() {
  const queryClient = useQueryClient();
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const [editCat, setEditCat] = useState<Category | null>(null);
  const [editName, setEditName] = useState('');
  const [editDesc, setEditDesc] = useState('');

  const query = useQuery({
    queryKey: ['admin', 'categories'],
    queryFn: async () => (await apiClient.get<ApiResponse<Category[]>>('/admin/categories')).data.data,
  });

  const invalidate = () => void queryClient.invalidateQueries({ queryKey: ['admin', 'categories'] });

  const createMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post('/admin/categories', { name, description });
    },
    onSuccess: () => {
      setName('');
      setDescription('');
      invalidate();
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const updateMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      if (!editCat) return;
      setErrMsg(null);
      await apiClient.put(`/admin/categories/${editCat.id}`, { name: editName, description: editDesc });
    },
    onSuccess: () => {
      setEditCat(null);
      invalidate();
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const toggleMutation = useMutation({
    mutationFn: async ({ id, active }: { id: string; active: boolean }) => {
      await apiClient.patch(`/admin/categories/${id}/status`, { active });
    },
    onSuccess: invalidate,
  });

  const deleteMutation = useMutation({
    mutationFn: async (id: string) => {
      setErrMsg(null);
      await apiClient.delete(`/admin/categories/${id}`);
    },
    onSuccess: invalidate,
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Categories</h1>
        <p className="text-sm text-slate-600">Create, edit, enable/disable, or delete event discovery categories.</p>
      </div>

      {errMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errMsg}</div>}

      <form onSubmit={(e) => createMutation.mutate(e)} className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-5 sm:grid-cols-3">
        <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="Category Name" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
        <input value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Short Description" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
        <button type="submit" disabled={createMutation.isPending} className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white">
          <Plus className="h-4 w-4" /> Create Category
        </button>
      </form>

      {query.isLoading ? (
        <LoadingState label="Loading categories..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : (
        <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white">
          {query.data?.map((cat) => (
            <div key={cat.id} className="flex flex-wrap items-center justify-between gap-2 p-4">
              <div>
                <p className="font-semibold text-slate-900">{cat.name} <span className="font-mono text-xs text-slate-400">/{cat.slug}</span></p>
                {cat.description && <p className="text-xs text-slate-500">{cat.description}</p>}
              </div>
              <div className="flex items-center gap-2">
                <StatusBadge status={cat.active ? 'ACTIVE' : 'SUSPENDED'} />
                <button
                  type="button"
                  onClick={() => {
                    setEditCat(cat);
                    setEditName(cat.name);
                    setEditDesc(cat.description || '');
                  }}
                  className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50"
                >
                  <Edit2 className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => toggleMutation.mutate({ id: cat.id, active: !cat.active })}
                  className="rounded-lg border border-slate-300 px-3 py-1 text-xs font-semibold text-slate-700"
                >
                  {cat.active ? 'Disable' : 'Enable'}
                </button>
                <button
                  type="button"
                  onClick={() => deleteMutation.mutate(cat.id)}
                  className="rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {editCat && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={(e) => updateMutation.mutate(e)} className="w-full max-w-md space-y-3 rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">Edit Category</h2>
              <button type="button" onClick={() => setEditCat(null)}><X className="h-5 w-5 text-slate-400" /></button>
            </div>
            <input required value={editName} onChange={(e) => setEditName(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <input value={editDesc} onChange={(e) => setEditDesc(e.target.value)} placeholder="Description" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <button type="submit" disabled={updateMutation.isPending} className="w-full rounded-xl bg-indigo-600 py-2 text-sm font-semibold text-white">Save Changes</button>
          </form>
        </div>
      )}
    </div>
  );
}
