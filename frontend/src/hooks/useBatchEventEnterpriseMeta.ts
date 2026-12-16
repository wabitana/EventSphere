import { useEffect, useMemo, useState } from 'react';
import { apiClient } from '../lib/apiClient';
import type { ApiResponse, EventEnterpriseMetaSummary, EventSummary } from '../types/api';

export function useBatchEventEnterpriseMeta(events: EventSummary[] | undefined) {
  const [map, setMap] = useState<Record<string, EventEnterpriseMetaSummary>>({});
  const idsKey = useMemo(() => (events ?? []).map((e) => e.id).sort().join(','), [events]);

  useEffect(() => {
    const ids = (events ?? []).map((e) => e.id);
    if (ids.length === 0) return;
    let cancelled = false;
    apiClient
      .post<ApiResponse<Record<string, EventEnterpriseMetaSummary>>>('/events/enterprise/batch', {
        eventIds: ids.slice(0, 50),
      })
      .then((res) => {
        if (!cancelled) setMap((prev) => ({ ...prev, ...res.data.data }));
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [idsKey, events]);

  return map;
}
