import { Link } from 'react-router-dom';
import { Calendar, MapPin, Star } from 'lucide-react';
import type { EventSummary } from '../../types/api';
import { formatCurrency, formatEventDate } from '../../lib/format';

export function EventCard({ event }: { event: EventSummary }) {
  const priceLabel =
    event.minTicketPrice === null
      ? 'View Tickets'
      : event.minTicketPrice === 0
        ? 'Free'
        : `From ${formatCurrency(event.minTicketPrice, event.currency)}`;

  return (
    <Link
      to={`/events/${event.id}`}
      className="group flex flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xs transition hover:-translate-y-0.5 hover:shadow-md"
    >
      <div className="relative h-44 bg-gradient-to-br from-indigo-600 via-indigo-700 to-slate-900">
        {event.coverImageUrl ? (
          <img
            src={event.coverImageUrl}
            alt={event.title}
            className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
          />
        ) : (
          <div className="flex h-full items-center justify-center px-4 text-center text-sm font-semibold text-indigo-100">
            {event.category.name}
          </div>
        )}
        <div className="absolute left-3 top-3 flex gap-2">
          <span className="rounded-full bg-white/95 px-2.5 py-0.5 text-xs font-semibold text-slate-800 shadow-xs">
            {event.category.name}
          </span>
          {event.featured && (
            <span className="inline-flex items-center gap-1 rounded-full bg-amber-400 px-2.5 py-0.5 text-xs font-semibold text-slate-950">
              <Star className="h-3 w-3 fill-current" /> Featured
            </span>
          )}
        </div>
      </div>

      <div className="flex flex-1 flex-col p-4">
        <h3 className="line-clamp-2 text-base font-bold text-slate-900 group-hover:text-indigo-600">
          {event.title}
        </h3>
        <div className="mt-2.5 space-y-1.5 text-xs text-slate-600">
          <div className="flex items-center gap-1.5">
            <Calendar className="h-3.5 w-3.5 shrink-0 text-indigo-600" />
            <span>{formatEventDate(event.startAt, event.timezone)}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <MapPin className="h-3.5 w-3.5 shrink-0 text-indigo-600" />
            <span className="truncate">
              {event.venue.name}, {event.venue.city}
            </span>
          </div>
        </div>
        <div className="mt-auto flex items-center justify-between border-t border-slate-100 pt-3.5 text-sm">
          <span className="truncate text-xs text-slate-500">By {event.organizerName}</span>
          <span className="font-bold text-indigo-600">{priceLabel}</span>
        </div>
      </div>
    </Link>
  );
}
