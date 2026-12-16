import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Bookmark, Calendar, Eye, Globe, Heart, MapPin, MessageCircle, Share2, Star, Video } from 'lucide-react';
import { apiClient } from '../../lib/apiClient';
import { formatCurrency, formatEventDate, getEventCountdown } from '../../lib/format';
import { convertCurrencyAmount } from '../../lib/i18n';
import { useOptionalAuth } from '../../context/AuthContext';
import { useOptionalPreferences } from '../../context/PreferencesContext';
import type {
  ApiResponse,
  EventEngagementSummary,
  EventEnterpriseMetaSummary,
  EventSummary,
} from '../../types/api';
import { EventShareModal } from './EventShareModal';

interface EventCardProps {
  event: EventSummary;
  engagement?: EventEngagementSummary;
  meta?: EventEnterpriseMetaSummary;
  onEngagementChange?: (updated: EventEngagementSummary) => void;
}

export function EventCard({ event, engagement, meta, onEngagementChange }: EventCardProps) {
  const auth = useOptionalAuth();
  const prefs = useOptionalPreferences();
  const isAuthenticated = Boolean(auth?.isAuthenticated);
  const navigate = useNavigate();

  const [localEng, setLocalEng] = useState<EventEngagementSummary>(
    engagement ?? {
      eventId: event.id,
      likesCount: 0,
      likedByMe: false,
      commentsCount: 0,
      sharesCount: 0,
      savesCount: 0,
      savedByMe: false,
    }
  );
  const [busyAction, setBusyAction] = useState<'like' | 'save' | null>(null);
  const [shareOpen, setShareOpen] = useState(false);

  useEffect(() => {
    if (engagement) {
      setLocalEng(engagement);
    }
  }, [engagement]);

  const applyUpdate = (updated: EventEngagementSummary) => {
    setLocalEng(updated);
    onEngagementChange?.(updated);
  };

  const handleToggle = async (kind: 'like' | 'save') => {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: `/events/${event.id}` } });
      return;
    }
    if (busyAction) return;
    try {
      setBusyAction(kind);
      const res = await apiClient.post<ApiResponse<EventEngagementSummary>>(
        `/events/${event.id}/interactions/${kind}/toggle`
      );
      applyUpdate(res.data.data);
    } catch {
      // ignore transient network errors
    } finally {
      setBusyAction(null);
    }
  };

  const priceLabel =
    event.minTicketPrice === null
      ? 'View Tickets'
      : event.minTicketPrice === 0
        ? 'Free'
        : `From ${formatCurrency(event.minTicketPrice, event.currency)}`;

  const convertedPrice =
    event.minTicketPrice && event.minTicketPrice > 0 && prefs
      ? convertCurrencyAmount(event.minTicketPrice, event.currency, prefs.displayCurrency)
      : null;

  const countdown = getEventCountdown(event.startAt, event.endAt);

  return (
    <div className="group flex flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xs transition hover:-translate-y-0.5 hover:shadow-md">
      <Link to={`/events/${event.id}`} className="flex flex-1 flex-col">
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
          <div className="absolute left-3 top-3 flex flex-wrap gap-1.5">
            <span className="rounded-full bg-white/95 px-2.5 py-0.5 text-xs font-semibold text-slate-800 shadow-xs">
              {event.category.name}
            </span>
            {event.featured && (
              <span className="inline-flex items-center gap-1 rounded-full bg-amber-400 px-2.5 py-0.5 text-xs font-semibold text-slate-950">
                <Star className="h-3 w-3 fill-current" /> Featured
              </span>
            )}
            {meta && meta.eventFormat !== 'IN_PERSON' && (
              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/95 px-2.5 py-0.5 text-[11px] font-semibold text-white">
                <Video className="h-3 w-3" /> {meta.eventFormat}
              </span>
            )}
          </div>
          {countdown.label && (
            <div className="absolute right-3 top-3">
              <span
                className={`rounded-full px-2.5 py-0.5 text-[11px] font-bold shadow-xs ${
                  countdown.live
                    ? 'bg-rose-600 text-white'
                    : countdown.ended
                      ? 'bg-slate-800/80 text-slate-200'
                      : 'bg-slate-900/80 text-white'
                }`}
              >
                {countdown.label}
              </span>
            </div>
          )}
        </div>

        <div className="flex flex-1 flex-col p-4 pb-3">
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
          <div className="mt-auto flex items-center justify-between gap-2 pt-3.5 text-sm">
            <div className="min-w-0">
              <span className="block truncate text-xs text-slate-500">By {event.organizerName}</span>
              {meta && (
                <span className="mt-0.5 inline-flex items-center gap-2 text-[11px] text-slate-400">
                  <span className="inline-flex items-center gap-0.5 uppercase"><Globe className="h-3 w-3" /> {meta.eventLanguage}</span>
                  <span className="inline-flex items-center gap-0.5"><Eye className="h-3 w-3" /> {meta.viewsCount}</span>
                </span>
              )}
            </div>
            <div className="text-right">
              <span className="font-bold text-indigo-600">{priceLabel}</span>
              {convertedPrice !== null && prefs && (
                <span className="block text-[11px] text-slate-400">
                  &approx; {formatCurrency(convertedPrice, prefs.displayCurrency)}
                </span>
              )}
            </div>
          </div>
        </div>
      </Link>

      <div className="grid grid-cols-4 border-t border-slate-100 bg-slate-50/70 text-xs font-medium text-slate-600">
        <button
          type="button"
          disabled={busyAction === 'like'}
          onClick={() => void handleToggle('like')}
          aria-label={`Like ${event.title}`}
          className={`flex items-center justify-center gap-1 py-2.5 transition hover:bg-slate-100 ${
            localEng.likedByMe ? 'font-semibold text-rose-600' : ''
          }`}
        >
          <Heart className={`h-3.5 w-3.5 ${localEng.likedByMe ? 'fill-current' : ''}`} />
          <span>{localEng.likesCount}</span>
        </button>

        <Link
          to={`/events/${event.id}#comments`}
          aria-label={`Comment on ${event.title}`}
          className="flex items-center justify-center gap-1 border-l border-slate-100 py-2.5 transition hover:bg-slate-100 hover:text-indigo-600"
        >
          <MessageCircle className="h-3.5 w-3.5" />
          <span>{localEng.commentsCount}</span>
        </Link>

        <button
          type="button"
          onClick={() => setShareOpen(true)}
          aria-label={`Share ${event.title}`}
          className="flex items-center justify-center gap-1 border-l border-slate-100 py-2.5 transition hover:bg-slate-100 hover:text-indigo-600"
        >
          <Share2 className="h-3.5 w-3.5" />
          <span>{localEng.sharesCount}</span>
        </button>

        <button
          type="button"
          disabled={busyAction === 'save'}
          onClick={() => void handleToggle('save')}
          aria-label={`Save ${event.title}`}
          className={`flex items-center justify-center gap-1 border-l border-slate-100 py-2.5 transition hover:bg-slate-100 ${
            localEng.savedByMe ? 'font-semibold text-indigo-600' : ''
          }`}
        >
          <Bookmark className={`h-3.5 w-3.5 ${localEng.savedByMe ? 'fill-current' : ''}`} />
          <span>{localEng.savesCount}</span>
        </button>
      </div>

      {shareOpen && (
        <EventShareModal
          eventId={event.id}
          eventTitle={event.title}
          onClose={() => setShareOpen(false)}
          onShared={applyUpdate}
        />
      )}
    </div>
  );
}
