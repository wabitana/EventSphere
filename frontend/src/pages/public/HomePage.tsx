import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowRight, CalendarCheck2, QrCode, Search, ShieldCheck } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { useOptionalPreferences } from '../../context/PreferencesContext';
import type { ApiResponse, Category, EventSummary, PagedResponse } from '../../types/api';
import { EventCard } from '../../components/events/EventCard';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/Feedback';
import { useBatchEventEngagements } from '../../hooks/useBatchEventEngagements';
import { useBatchEventEnterpriseMeta } from '../../hooks/useBatchEventEnterpriseMeta';

export function HomePage() {
  const navigate = useNavigate();
  const prefs = useOptionalPreferences();
  const t = prefs?.t ?? ((_k: string, fb?: string) => fb || '');
  const [searchTerm, setSearchTerm] = useState('');

  const featuredQuery = useQuery({
    queryKey: ['events', 'featured'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>('/events/featured?size=3');
      return res.data.data;
    },
  });

  const upcomingQuery = useQuery({
    queryKey: ['events', 'upcoming'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>('/events?size=6');
      return res.data.data;
    },
  });

  const categoriesQuery = useQuery({
    queryKey: ['categories', 'active'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<Category[]>>('/categories');
      return res.data.data;
    },
  });

  const allHomeEvents = [
    ...(featuredQuery.data?.content ?? []),
    ...(upcomingQuery.data?.content ?? []),
  ];
  const { engagements, updateEngagement } = useBatchEventEngagements(allHomeEvents);
  const metaMap = useBatchEventEnterpriseMeta(allHomeEvents);

  const handleSearch = (e: FormEvent) => {
    e.preventDefault();
    const q = searchTerm.trim();
    navigate(q ? `/events?q=${encodeURIComponent(q)}` : '/events');
  };

  return (
    <div>
      <section className="bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 py-20 text-white">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <div className="max-w-3xl">
            <h1 className="text-4xl font-extrabold tracking-tight sm:text-5xl">
              {t('hero.title', 'Discover extraordinary events. Enter seamlessly with verified QR tickets.')}
            </h1>
            <p className="mt-4 text-lg text-slate-300">
              {t(
                'hero.subtitle',
                'EventSphere connects event organizers and attendees with real-time seat inventory, local and international payment gateways, and atomic QR gate validation.'
              )}
            </p>

            <form onSubmit={handleSearch} className="mt-8 flex flex-col gap-3 sm:flex-row">
              <div className="relative flex-1">
                <Search className="pointer-events-none absolute left-3.5 top-3.5 h-5 w-5 text-slate-400" />
                <input
                  type="text"
                  value={searchTerm}
                  onChange={(e) => setSearchTerm(e.target.value)}
                  placeholder="Search conferences, concerts, workshops, or cities..."
                  className="w-full rounded-xl border border-slate-700 bg-slate-800/90 py-3 pl-11 pr-4 text-sm text-white placeholder-slate-400 focus:border-indigo-400 focus:outline-none"
                />
              </div>
              <button
                type="submit"
                className="inline-flex items-center justify-center gap-2 rounded-xl bg-indigo-600 px-6 py-3 text-sm font-semibold text-white hover:bg-indigo-500"
              >
                <span>{t('hero.cta', 'Explore Events')}</span>
                <ArrowRight className="h-4 w-4" />
              </button>
            </form>
            <div className="mt-4 flex flex-wrap gap-2 text-xs">
              <Link to="/events?maxPrice=0" className="rounded-full bg-white/10 px-3 py-1 font-medium text-indigo-100 hover:bg-white/20">
                Free Events
              </Link>
              <Link to="/events?format=VIRTUAL" className="rounded-full bg-white/10 px-3 py-1 font-medium text-indigo-100 hover:bg-white/20">
                Online &amp; Virtual
              </Link>
              <Link to="/events?format=HYBRID" className="rounded-full bg-white/10 px-3 py-1 font-medium text-indigo-100 hover:bg-white/20">
                Hybrid Summits
              </Link>
              <Link to="/events?featured=true" className="rounded-full bg-white/10 px-3 py-1 font-medium text-indigo-100 hover:bg-white/20">
                Featured Picks
              </Link>
            </div>
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="grid gap-6 md:grid-cols-3">
          <div className="rounded-xl border border-slate-200 bg-white p-6">
            <CalendarCheck2 className="h-7 w-7 text-indigo-600" />
            <h2 className="mt-3 text-base font-bold text-slate-900">Real-Time Inventory</h2>
            <p className="mt-1 text-sm text-slate-600">
              Reservations lock ticket availability server-side so you never lose confirmed seats to overselling.
            </p>
          </div>
          <div className="rounded-xl border border-slate-200 bg-white p-6">
            <ShieldCheck className="h-7 w-7 text-indigo-600" />
            <h2 className="mt-3 text-base font-bold text-slate-900">Verified Payments</h2>
            <p className="mt-1 text-sm text-slate-600">
              Integrated with Chapa, Telebirr, and sandbox testing with server-side payment verification.
            </p>
          </div>
          <div className="rounded-xl border border-slate-200 bg-white p-6">
            <QrCode className="h-7 w-7 text-indigo-600" />
            <h2 className="mt-3 text-base font-bold text-slate-900">Cryptographic QR Tickets</h2>
            <p className="mt-1 text-sm text-slate-600">
              Every ticket carries a unique HMAC-signed QR payload validated atomically at event gates.
            </p>
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between">
          <h2 className="text-xl font-bold text-slate-900">Browse by Category</h2>
          <Link to="/categories" className="text-sm font-semibold text-indigo-600 hover:text-indigo-700">
            All categories &rarr;
          </Link>
        </div>
        {categoriesQuery.isLoading ? (
          <LoadingState label="Loading categories..." />
        ) : categoriesQuery.isError ? (
          <ErrorState message={getApiErrorMessage(categoriesQuery.error)} />
        ) : (
          <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
            {categoriesQuery.data?.map((cat) => (
              <Link
                key={cat.id}
                to={`/events?categorySlug=${encodeURIComponent(cat.slug)}`}
                className="rounded-xl border border-slate-200 bg-white p-4 text-center transition hover:border-indigo-300 hover:shadow-xs"
              >
                <p className="text-sm font-semibold text-slate-900">{cat.name}</p>
              </Link>
            ))}
          </div>
        )}
      </section>

      {featuredQuery.data && featuredQuery.data.content.length > 0 && (
        <section className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
          <div className="flex items-center justify-between">
            <h2 className="text-xl font-bold text-slate-900">Featured Events</h2>
            <Link to="/events?featured=true" className="text-sm font-semibold text-indigo-600 hover:text-indigo-700">
              View featured &rarr;
            </Link>
          </div>
          <div className="mt-5 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {featuredQuery.data.content.map((event) => (
              <EventCard
                key={event.id}
                event={event}
                engagement={engagements[event.id]}
                meta={metaMap[event.id]}
                onEngagementChange={updateEngagement}
              />
            ))}
          </div>
        </section>
      )}

      <section className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between">
          <h2 className="text-xl font-bold text-slate-900">Upcoming Events</h2>
          <Link to="/events" className="text-sm font-semibold text-indigo-600 hover:text-indigo-700">
            Discover all &rarr;
          </Link>
        </div>

        <div className="mt-5">
          {upcomingQuery.isLoading ? (
            <LoadingState label="Loading upcoming events..." />
          ) : upcomingQuery.isError ? (
            <ErrorState message={getApiErrorMessage(upcomingQuery.error)} onRetry={() => void upcomingQuery.refetch()} />
          ) : !upcomingQuery.data || upcomingQuery.data.content.length === 0 ? (
            <EmptyState
              title="No published events yet"
              description="Organizers are preparing upcoming events. Check back soon or create an organizer account."
              action={
                <Link to="/register" className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white">
                  Host an Event
                </Link>
              }
            />
          ) : (
            <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {upcomingQuery.data.content.map((event) => (
                <EventCard
                  key={event.id}
                  event={event}
                  engagement={engagements[event.id]}
                  onEngagementChange={updateEngagement}
                />
              ))}
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
