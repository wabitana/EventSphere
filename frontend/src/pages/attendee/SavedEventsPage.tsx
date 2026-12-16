import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Bookmark } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, EventSummary, PagedResponse } from '../../types/api';
import { EventCard } from '../../components/events/EventCard';
import { EmptyState, ErrorState, LoadingState, PaginationControls } from '../../components/ui/Feedback';
import { useBatchEventEngagements } from '../../hooks/useBatchEventEngagements';

export function SavedEventsPage() {
  const [page, setPage] = useState(0);

  const query = useQuery({
    queryKey: ['bookmarks', 'me', page],
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>(`/bookmarks/me?page=${page}&size=12`)).data.data,
  });

  const { engagements, updateEngagement } = useBatchEventEngagements(query.data?.content);

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
            <Bookmark className="h-6 w-6 text-indigo-600" /> Saved Events
          </h1>
          <p className="text-sm text-slate-600">Events you bookmarked to revisit or book later.</p>
        </div>
        <Link to="/events" className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
          Browse Events
        </Link>
      </div>

      {query.isLoading ? (
        <LoadingState label="Loading saved events..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState
          title="No saved events yet"
          description="Bookmark any event from its details page to keep track of it here."
        />
      ) : (
        <>
          <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {query.data.content.map((event) => (
              <EventCard
                key={event.id}
                event={event}
                engagement={engagements[event.id]}
                onEngagementChange={updateEngagement}
              />
            ))}
          </div>
          <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
        </>
      )}
    </div>
  );
}
