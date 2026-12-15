import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Save } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, PlatformSetting } from '../../types/api';
import { ErrorState, LoadingState } from '../../components/ui/Feedback';

export function SystemSettingsPage() {
  const queryClient = useQueryClient();
  const [draftValues, setDraftValues] = useState<Record<string, string>>({});
  const [msg, setMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['admin', 'settings'],
    queryFn: async () => (await apiClient.get<ApiResponse<PlatformSetting[]>>('/admin/settings')).data.data,
  });

  const saveMutation = useMutation({
    mutationFn: async ({ key, value }: { key: string; value: string }) => {
      setMsg(null);
      await apiClient.put(`/admin/settings/${encodeURIComponent(key)}`, { value });
    },
    onSuccess: () => {
      setMsg('Setting updated.');
      void queryClient.invalidateQueries({ queryKey: ['admin', 'settings'] });
    },
    onError: (err) => setMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">System Settings</h1>
        <p className="text-sm text-slate-600">Manage global fee rates, reservation timeouts, and platform defaults.</p>
      </div>

      {msg && <p className="rounded-lg bg-slate-100 p-3 text-sm text-slate-800">{msg}</p>}

      {query.isLoading ? (
        <LoadingState label="Loading platform settings..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} />
      ) : (
        <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white">
          {query.data?.map((s) => {
            const val = draftValues[s.settingKey] ?? s.settingValue;
            return (
              <div key={s.id} className="flex flex-wrap items-center justify-between gap-4 p-5">
                <div className="max-w-lg">
                  <p className="font-mono text-sm font-bold text-slate-900">{s.settingKey}</p>
                  {s.description && <p className="mt-0.5 text-xs text-slate-500">{s.description}</p>}
                </div>
                <div className="flex items-center gap-2">
                  <input
                    value={val}
                    onChange={(e) => setDraftValues((prev) => ({ ...prev, [s.settingKey]: e.target.value }))}
                    className="w-40 rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
                  />
                  <button
                    type="button"
                    onClick={() => saveMutation.mutate({ key: s.settingKey, value: val })}
                    className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                  >
                    <Save className="h-3.5 w-3.5" /> Save
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
