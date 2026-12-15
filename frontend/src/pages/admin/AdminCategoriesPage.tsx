import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, Category } from '../../types/api';
import { ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';

export function AdminCategoriesPage() {
  const queryClient = useQueryClient();
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['admin', 'categories'],
    queryFn: async () => (await apiClient.get<ApiResponse<Category[]>>('/admin/categories')).data.data,
  });

  const createMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post('/admin/categories', { name, description });
    },
    onSuccess: () => {
      setName('');
      setDescription('');
      void queryClient.invalidateQueries({ queryKey: ['admin', 'categories'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const toggleMutation = useMutation({
    mutationFn: async ({ id, active }: { id: string; active: boolean }) => {
      await apiClient.patch(`/admin/categories/${id}/status`, { active });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['admin', 'categories'] }),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Categories</h1>
        <p className="text-sm text-slate-600">Manage event discovery categories across the platform.</p>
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
            <div key={cat.id} className="flex items-center justify-between p-4">
              <div>
                <p className="font-semibold text-slate-900">{cat.name} <span className="font-mono text-xs text-slate-400">/{cat.slug}</span></p>
                {cat.description && <p className="text-xs text-slate-500">{cat.description}</p>}
              </div>
              <div className="flex items-center gap-3">
                <StatusBadge status={cat.active ? 'ACTIVE' : 'SUSPENDED'} />
                <button
                  type="button"
                  onClick={() => toggleMutation.mutate({ id: cat.id, active: !cat.active })}
                  className="rounded-lg border border-slate-300 px-3 py-1 text-xs font-semibold text-slate-700"
                >
                  {cat.active ? 'Disable' : 'Enable'}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
