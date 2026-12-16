import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowRight, CalendarDays, Command, Search, X } from 'lucide-react';
import { apiClient } from '../../lib/apiClient';
import { useAuth } from '../../context/AuthContext';
import { portalHomeForRole } from '../auth/RouteGuards';
import type { ApiResponse, EventSummary, PagedResponse } from '../../types/api';

export function CommandPalette({ open, onClose }: { open: boolean; onClose: () => void }) {
  const [queryText, setQueryText] = useState('');
  const navigate = useNavigate();
  const { user, isAuthenticated } = useAuth();

  useEffect(() => {
    const handler = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        if (open) onClose();
      } else if (e.key === 'Escape' && open) {
        onClose();
      }
    };
    window.addEventListener('keydown', handler);
    return () => window.removeEventListener('keydown', handler);
  }, [open, onClose]);

  const eventsQuery = useQuery({
    queryKey: ['command-palette', 'events', queryText],
    enabled: open,
    queryFn: async () => {
      const q = queryText.trim();
      const url = q ? `/events?q=${encodeURIComponent(q)}&size=6` : '/events?size=6';
      return (await apiClient.get<ApiResponse<PagedResponse<EventSummary>>>(url)).data.data;
    },
  });

  if (!open) return null;

  const go = (to: string) => {
    onClose();
    navigate(to);
  };

  const quickLinks = [
    { label: 'Discover All Events', to: '/events' },
    { label: 'Browse Categories', to: '/categories' },
    ...(isAuthenticated && user
      ? [
          { label: `Open ${user.role.replace('_', ' ')} Portal`, to: portalHomeForRole(user.role) },
          { label: 'My Saved Bookmarks', to: '/attendee/saved' },
          { label: 'My Digital Tickets', to: '/attendee/tickets' },
        ]
      : [
          { label: 'Sign In', to: '/login' },
          { label: 'Create Account', to: '/register' },
        ]),
  ];

  return (
    <div className="fixed inset-0 z-50 flex items-start justify-center bg-slate-900/50 px-4 pt-20 backdrop-blur-xs" onClick={onClose}>
      <div
        className="w-full max-w-xl overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-3 border-b border-slate-200 px-4 py-3">
          <Search className="h-5 w-5 text-indigo-600" />
          <input
            autoFocus
            type="text"
            value={queryText}
            onChange={(e) => setQueryText(e.target.value)}
            placeholder="Search events by title, city, or jump to a page..."
            className="flex-1 text-sm text-slate-900 placeholder-slate-400 focus:outline-none"
          />
          <button type="button" onClick={onClose} className="rounded p-1 text-slate-400 hover:bg-slate-100">
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="max-h-96 divide-y divide-slate-100 overflow-y-auto p-3">
          <div className="pb-3">
            <p className="px-2 pb-1.5 text-[11px] font-bold uppercase tracking-wider text-slate-400">
              Published Events
            </p>
            {eventsQuery.isLoading ? (
              <p className="px-2 py-2 text-xs text-slate-500">Searching...</p>
            ) : !eventsQuery.data?.content.length ? (
              <p className="px-2 py-2 text-xs text-slate-500">No matching events found.</p>
            ) : (
              eventsQuery.data.content.map((ev) => (
                <button
                  key={ev.id}
                  type="button"
                  onClick={() => go(`/events/${ev.id}`)}
                  className="flex w-full items-center justify-between rounded-lg px-2.5 py-2 text-left text-sm hover:bg-indigo-50"
                >
                  <div className="flex items-center gap-2.5 truncate">
                    <CalendarDays className="h-4 w-4 shrink-0 text-indigo-600" />
                    <div className="truncate">
                      <p className="truncate font-semibold text-slate-900">{ev.title}</p>
                      <p className="truncate text-xs text-slate-500">{ev.venue.city} &middot; {ev.category.name}</p>
                    </div>
                  </div>
                  <ArrowRight className="h-4 w-4 shrink-0 text-slate-400" />
                </button>
              ))
            )}
          </div>

          <div className="pt-3">
            <p className="px-2 pb-1.5 text-[11px] font-bold uppercase tracking-wider text-slate-400">
              Quick Navigation
            </p>
            <div className="grid gap-1 sm:grid-cols-2">
              {quickLinks.map((q) => (
                <button
                  key={q.to}
                  type="button"
                  onClick={() => go(q.to)}
                  className="flex items-center justify-between rounded-lg px-2.5 py-2 text-left text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  <span>{q.label}</span>
                  <ArrowRight className="h-3.5 w-3.5 text-slate-400" />
                </button>
              ))}
            </div>
          </div>
        </div>

        <div className="flex items-center justify-between border-t border-slate-100 bg-slate-50 px-4 py-2 text-[11px] text-slate-500">
          <span className="inline-flex items-center gap-1"><Command className="h-3 w-3" /> Quick Search</span>
          <span>ESC to close</span>
        </div>
      </div>
    </div>
  );
}
