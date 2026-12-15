import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowRight, Tag } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, Category } from '../../types/api';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/Feedback';

export function CategoriesPage() {
  const query = useQuery({
    queryKey: ['categories', 'active'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<Category[]>>('/categories');
      return res.data.data;
    },
  });

  return (
    <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
      <h1 className="text-3xl font-bold text-slate-900">Event Categories</h1>
      <p className="mt-2 text-sm text-slate-600">Explore curated event categories across EventSphere.</p>

      <div className="mt-8">
        {query.isLoading ? (
          <LoadingState label="Loading categories..." />
        ) : query.isError ? (
          <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
        ) : !query.data || query.data.length === 0 ? (
          <EmptyState title="No categories available" description="Categories will appear here once enabled." />
        ) : (
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {query.data.map((cat) => (
              <Link
                key={cat.id}
                to={`/events?categorySlug=${encodeURIComponent(cat.slug)}`}
                className="group rounded-xl border border-slate-200 bg-white p-6 transition hover:border-indigo-300 hover:shadow-md"
              >
                <div className="flex items-center justify-between">
                  <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600">
                    <Tag className="h-5 w-5" />
                  </span>
                  <ArrowRight className="h-4 w-4 text-slate-400 transition group-hover:translate-x-1 group-hover:text-indigo-600" />
                </div>
                <h2 className="mt-4 text-lg font-bold text-slate-900">{cat.name}</h2>
                <p className="mt-1 text-sm text-slate-600">
                  {cat.description || 'Browse published events in this category.'}
                </p>
              </Link>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
