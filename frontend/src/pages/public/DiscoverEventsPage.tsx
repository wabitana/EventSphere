import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Filter, Search } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, Category, EventSummary, PagedResponse } from '../../types/api';
import { EventCard } from '../../components/events/EventCard';
import { EmptyState, ErrorState, LoadingState, PaginationControls } from '../../components/ui/Feedback';
import { useBatchEventEngagements } from '../../hooks/useBatchEventEngagements';
import { useBatchEventEnterpriseMeta } from '../../hooks/useBatchEventEnterpriseMeta';

export function DiscoverEventsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [page, setPage] = useState(0);

  const [q, setQ] = useState(searchParams.get('q') || '');
  const [categorySlug, setCategorySlug] = useState(searchParams.get('categorySlug') || '');
  const [city, setCity] = useState(searchParams.get('city') || '');
  const [minPrice, setMinPrice] = useState(searchParams.get('minPrice') || '');
  const [maxPrice, setMaxPrice] = useState(searchParams.get('maxPrice') || '');
  const [startFrom, setStartFrom] = useState(searchParams.get('startFrom') || '');
  const [formatFilter, setFormatFilter] = useState(searchParams.get('format') || '');
  const [languageFilter, setLanguageFilter] = useState('');
  const [sortBy, setSortBy] = useState<'SOONEST' | 'POPULAR' | 'PRICE_LOW'>('SOONEST');

  const categoriesQuery = useQuery({
    queryKey: ['categories', 'active'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<Category[]>>('/categories');
      return res.data.data;
    },
  });

  const eventsQuery = useQuery({
    queryKey: ['events', 'discover', { q, categorySlug, city, minPrice, maxPrice, startFrom, page }],
    queryFn: async () => {
      const params = new URLSearchParams();
      params.set('page', String(page));
      params.set('size', '9');
      if (q.trim()) params.set('q', q.trim());
      if (categorySlug) params.set('categorySlug', categorySlug);
      if (city.trim()) params.set('city', city.trim());
      if (minPrice) params.set('minPrice', minPrice);
      if (maxPrice) params.set('maxPrice', maxPrice);
      if (startFrom) params.set('startFrom', new Date(startFrom).toISOString());
      if (searchParams.get('featured') === 'true') params.set('featured', 'true');

      const res = await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>(`/events?${params.toString()}`);
      return res.data.data;
    },
  });

  const { engagements, updateEngagement } = useBatchEventEngagements(eventsQuery.data?.content);
  const metaMap = useBatchEventEnterpriseMeta(eventsQuery.data?.content);

  const resetFilters = () => {
    setQ('');
    setCategorySlug('');
    setCity('');
    setMinPrice('');
    setMaxPrice('');
    setStartFrom('');
    setFormatFilter('');
    setLanguageFilter('');
    setSortBy('SOONEST');
    setPage(0);
    setSearchParams({});
  };

  const displayedEvents = [...(eventsQuery.data?.content ?? [])]
    .filter((ev) => {
      const m = metaMap[ev.id];
      if (formatFilter && m && m.eventFormat !== formatFilter) return false;
      if (languageFilter && m && m.eventLanguage !== languageFilter) return false;
      return true;
    })
    .sort((a, b) => {
      if (sortBy === 'POPULAR') {
        return (metaMap[b.id]?.viewsCount ?? 0) - (metaMap[a.id]?.viewsCount ?? 0);
      }
      if (sortBy === 'PRICE_LOW') {
        return (a.minTicketPrice ?? Number.MAX_SAFE_INTEGER) - (b.minTicketPrice ?? Number.MAX_SAFE_INTEGER);
      }
      return new Date(a.startAt).getTime() - new Date(b.startAt).getTime();
    });

  return (
    <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-slate-900">Discover Events</h1>
          <p className="mt-1 text-sm text-slate-600">
            Search live published events by category, location, date, or ticket price.
          </p>
        </div>
        <button
          type="button"
          onClick={resetFilters}
          className="self-start rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          Clear Filters
        </button>
      </div>

      <div className="mt-6 rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
        <div className="mb-3 flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
          <Filter className="h-3.5 w-3.5" /> Filter Events
        </div>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-6">
          <div className="relative lg:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={q}
              onChange={(e) => {
                setQ(e.target.value);
                setPage(0);
              }}
              placeholder="Keyword, venue, or title..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <select
            value={categorySlug}
            onChange={(e) => {
              setCategorySlug(e.target.value);
              setPage(0);
            }}
            aria-label="Category"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          >
            <option value="">All Categories</option>
            {categoriesQuery.data?.map((cat) => (
              <option key={cat.id} value={cat.slug}>
                {cat.name}
              </option>
            ))}
          </select>

          <input
            type="text"
            value={city}
            onChange={(e) => {
              setCity(e.target.value);
              setPage(0);
            }}
            placeholder="City (e.g. Addis Ababa)"
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          />

          <input
            type="date"
            value={startFrom}
            onChange={(e) => {
              setStartFrom(e.target.value);
              setPage(0);
            }}
            aria-label="Start date from"
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          />

          <div className="flex gap-2">
            <input
              type="number"
              min={0}
              value={minPrice}
              onChange={(e) => {
                setMinPrice(e.target.value);
                setPage(0);
              }}
              placeholder="Min"
              className="w-1/2 rounded-lg border border-slate-300 px-2.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
            <input
              type="number"
              min={0}
              value={maxPrice}
              onChange={(e) => {
                setMaxPrice(e.target.value);
                setPage(0);
              }}
              placeholder="Max"
              className="w-1/2 rounded-lg border border-slate-300 px-2.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
        </div>
        <div className="mt-3 flex flex-wrap items-center gap-2 border-t border-slate-100 pt-3 text-xs">
          <select value={formatFilter} onChange={(e) => setFormatFilter(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5">
            <option value="">All Formats</option>
            <option value="IN_PERSON">In-Person</option>
            <option value="VIRTUAL">Virtual / Online</option>
            <option value="HYBRID">Hybrid</option>
          </select>
          <select value={languageFilter} onChange={(e) => setLanguageFilter(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5">
            <option value="">All Languages</option>
            <option value="en">English</option>
            <option value="am">Amharic</option>
            <option value="fr">French</option>
            <option value="es">Spanish</option>
            <option value="ar">Arabic</option>
            <option value="de">German</option>
          </select>
          <button
            type="button"
            onClick={() => {
              setMaxPrice(maxPrice === '0' ? '' : '0');
              setPage(0);
            }}
            className={`rounded-lg border px-2.5 py-1.5 font-semibold ${
              maxPrice === '0' ? 'border-emerald-300 bg-emerald-50 text-emerald-800' : 'border-slate-300 bg-white text-slate-700'
            }`}
          >
            Free Events Only
          </button>
          <select value={sortBy} onChange={(e) => setSortBy(e.target.value as 'SOONEST' | 'POPULAR' | 'PRICE_LOW')} className="ml-auto rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 font-medium">
            <option value="SOONEST">Sort: Upcoming Soonest</option>
            <option value="POPULAR">Sort: Most Viewed</option>
            <option value="PRICE_LOW">Sort: Lowest Price</option>
          </select>
        </div>
      </div>

      <div className="mt-8">
        {eventsQuery.isLoading ? (
          <LoadingState label="Searching events..." />
        ) : eventsQuery.isError ? (
          <ErrorState message={getApiErrorMessage(eventsQuery.error)} onRetry={() => void eventsQuery.refetch()} />
        ) : !eventsQuery.data || eventsQuery.data.content.length === 0 ? (
          <EmptyState
            title="No matching events found"
            description="Try adjusting your search keywords, category, city, or price filter."
          />
        ) : (
          <>
            <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {displayedEvents.map((ev) => (
                <EventCard
                  key={ev.id}
                  event={ev}
                  engagement={engagements[ev.id]}
                  meta={metaMap[ev.id]}
                  onEngagementChange={updateEngagement}
                />
              ))}
            </div>
            <PaginationControls
              page={eventsQuery.data.page}
              totalPages={eventsQuery.data.totalPages}
              onPageChange={setPage}
            />
          </>
        )}
      </div>
    </div>
  );
}
