import { useEffect, useMemo, useState } from 'react';
import { apiClient } from '../lib/apiClient';
import { useAuth } from '../context/AuthContext';
import type { ApiResponse, EventEngagementSummary, EventSummary } from '../types/api';

export function useBatchEventEngagements(events: EventSummary[] | undefined) {
  const { isAuthenticated } = useAuth();
  const [map, setMap] = useState<Record<string, EventEngagementSummary>>({});

  const idsKey = useMemo(() => (events ?? []).map((e) => e.id).sort().join(','), [events]);

  useEffect(() => {
    const ids = (events ?? []).map((e) => e.id);
    if (ids.length === 0) return;

    let cancelled = false;
    apiClient
      .post<ApiResponse<Record<string, EventEngagementSummary>>>('/events/interactions/batch', {
        eventIds: ids.slice(0, 50),
      })
      .then((res) => {
        if (!cancelled) {
          setMap((prev) => ({ ...prev, ...res.data.data }));
        }
      })
      .catch(() => {
        // Non-blocking: EventCard renders cleanly even if batch summary is unavailable
      });

    return () => {
      cancelled = true;
    };
  }, [idsKey, isAuthenticated, events]);

  const updateEngagement = (updated: EventEngagementSummary) => {
    setMap((prev) => ({ ...prev, [updated.eventId]: updated }));
  };

  return { engagements: map, updateEngagement };
}
