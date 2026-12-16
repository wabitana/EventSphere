import { useEffect, useMemo, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Bookmark,
  Calendar,
  CalendarPlus,
  ChevronDown,
  Clock,
  CreditCard,
  Eye,
  Globe,
  Heart,
  HelpCircle,
  Lock,
  MapPin,
  Megaphone,
  MessageCircle,
  Percent,
  Share2,
  ShieldCheck,
  Sparkles,
  Star,
  Ticket,
  UserCheck,
  UserPlus,
  Users,
  Video,
} from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate, getEventCountdown } from '../../lib/format';
import { convertCurrencyAmount } from '../../lib/i18n';
import { useAuth } from '../../context/AuthContext';
import { useOptionalPreferences } from '../../context/PreferencesContext';
import type {
  ApiResponse,
  BookingDetail,
  EventAnnouncement,
  EventDetail,
  EventEngagementSummary,
  EventEnterpriseDetail,
  EventFaq,
  EventSession,
  OrganizerFollowStats,
  PagedResponse,
  Payment,
  PaymentProviderType,
  PromoValidation,
  ReviewItem,
  TicketType,
} from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';
import { EventShareModal } from '../../components/events/EventShareModal';
import { EventCommentsSection } from '../../components/events/EventCommentsSection';
import { EventEnterpriseSections } from '../../components/events/EventEnterpriseSections';
import { QuickChatDrawer, type QuickChatTarget } from '../../components/chat/QuickChatDrawer';

function toGoogleCalendarUrl(event: EventDetail) {
  const fmt = (iso: string) => iso.replace(/[-:]/g, '').replace(/\.\d{3}/, '');
  const params = new URLSearchParams({
    action: 'TEMPLATE',
    text: event.title,
    dates: `${fmt(event.startAt)}/${fmt(event.endAt)}`,
    details: event.description.slice(0, 500),
    location: `${event.venue.name}, ${event.venue.city}, ${event.venue.country}`,
  });
  return `https://calendar.google.com/calendar/render?${params.toString()}`;
}

function toOutlookCalendarUrl(event: EventDetail) {
  const params = new URLSearchParams({
    path: '/calendar/action/compose',
    rru: 'addevent',
    subject: event.title,
    startdt: event.startAt,
    enddt: event.endAt,
    body: event.description.slice(0, 500),
    location: `${event.venue.name}, ${event.venue.city}, ${event.venue.country}`,
  });
  return `https://outlook.live.com/calendar/0/deeplink/compose?${params.toString()}`;
}

export function EventDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const { user, isAuthenticated } = useAuth();
  const prefs = useOptionalPreferences();
  const navigate = useNavigate();
  const location = useLocation();
  const queryClient = useQueryClient();

  const [quantities, setQuantities] = useState<Record<string, number>>({});
  const [provider, setProvider] = useState<PaymentProviderType>('SANDBOX');
  const [bookingError, setBookingError] = useState<string | null>(null);
  const [promoInput, setPromoInput] = useState('');
  const [appliedPromo, setAppliedPromo] = useState<PromoValidation | null>(null);
  const [waitlistMsg, setWaitlistMsg] = useState<string | null>(null);
  const [openFaqId, setOpenFaqId] = useState<string | null>(null);
  const [shareOpen, setShareOpen] = useState(false);
  const [chatTarget, setChatTarget] = useState<QuickChatTarget | null>(null);

  useEffect(() => {
    if (location.hash === '#comments') {
      const timer = setTimeout(() => {
        document.getElementById('comments')?.scrollIntoView({ behavior: 'smooth' });
      }, 250);
      return () => clearTimeout(timer);
    }
  }, [location.hash]);

  const eventQuery = useQuery({
    queryKey: ['event', id],
    enabled: Boolean(id),
    queryFn: async () => (await apiClient.get<ApiResponse<EventDetail>>(`/events/${id}`)).data.data,
  });

  const ticketsQuery = useQuery({
    queryKey: ['event', id, 'tickets'],
    enabled: Boolean(id),
    queryFn: async () => (await apiClient.get<ApiResponse<TicketType[]>>(`/events/${id}/tickets`)).data.data,
  });

  const reviewsQuery = useQuery({
    queryKey: ['reviews', 'event', id],
    enabled: Boolean(id),
    retry: false,
    queryFn: async () => (await apiClient.get<ApiResponse<PagedResponse<ReviewItem>>>(`/reviews/event/${id}?size=5`)).data.data,
  });

  const sessionsQuery = useQuery({
    queryKey: ['events', id, 'sessions'],
    enabled: Boolean(id),
    queryFn: async () => (await apiClient.get<ApiResponse<EventSession[]>>(`/events/${id}/sessions`)).data.data,
  });

  const faqsQuery = useQuery({
    queryKey: ['events', id, 'faqs'],
    enabled: Boolean(id),
    queryFn: async () => (await apiClient.get<ApiResponse<EventFaq[]>>(`/events/${id}/faqs`)).data.data,
  });

  const announcementsQuery = useQuery({
    queryKey: ['events', id, 'announcements'],
    enabled: Boolean(id),
    queryFn: async () => (await apiClient.get<ApiResponse<EventAnnouncement[]>>(`/events/${id}/announcements`)).data.data,
  });

  const enterpriseQuery = useQuery({
    queryKey: ['events', id, 'enterprise', isAuthenticated],
    enabled: Boolean(id),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<EventEnterpriseDetail>>(`/events/${id}/enterprise`)).data.data,
  });

  useEffect(() => {
    if (!id) return;
    void apiClient.post(`/events/${id}/view`).catch(() => {});
  }, [id]);

  const interactionsQuery = useQuery({
    queryKey: ['events', id, 'interactions', isAuthenticated],
    enabled: Boolean(id),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<EventEngagementSummary>>(`/events/${id}/interactions`)).data.data,
  });

  const followStatsQuery = useQuery({
    queryKey: ['organizer', 'follow-stats', eventQuery.data?.organizerId],
    enabled: Boolean(eventQuery.data?.organizerId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<OrganizerFollowStats>>(`/organizers/${eventQuery.data?.organizerId}/followers/count`)).data.data,
  });

  const likeMutation = useMutation({
    mutationFn: async () =>
      (await apiClient.post<ApiResponse<EventEngagementSummary>>(`/events/${id}/interactions/like/toggle`)).data.data,
    onSuccess: (data) => {
      queryClient.setQueryData(['events', id, 'interactions', isAuthenticated], data);
    },
  });

  const saveMutation = useMutation({
    mutationFn: async () =>
      (await apiClient.post<ApiResponse<EventEngagementSummary>>(`/events/${id}/interactions/save/toggle`)).data.data,
    onSuccess: (data) => {
      queryClient.setQueryData(['events', id, 'interactions', isAuthenticated], data);
      void queryClient.invalidateQueries({ queryKey: ['bookmarks', 'me'] });
    },
  });

  const followMutation = useMutation({
    mutationFn: async (currentlyFollowing: boolean) => {
      const orgId = eventQuery.data?.organizerId;
      if (!orgId) return null;
      if (currentlyFollowing) {
        return (await apiClient.delete<ApiResponse<OrganizerFollowStats>>(`/organizers/${orgId}/follow`)).data.data;
      }
      return (await apiClient.post<ApiResponse<OrganizerFollowStats>>(`/organizers/${orgId}/follow`)).data.data;
    },
    onSuccess: (data) => {
      if (data && eventQuery.data?.organizerId) {
        queryClient.setQueryData(['organizer', 'follow-stats', eventQuery.data.organizerId], data);
        void queryClient.invalidateQueries({ queryKey: ['follows', 'me'] });
      }
    },
  });

  const waitlistMutation = useMutation({
    mutationFn: async (ticketTypeId: string) => {
      setWaitlistMsg(null);
      await apiClient.post('/waitlist', { eventId: id, ticketTypeId });
    },
    onSuccess: () => setWaitlistMsg('Added to waitlist! We will notify you automatically if spots reopen.'),
    onError: (err) => setWaitlistMsg(getApiErrorMessage(err)),
  });

  const selectedItems = useMemo(
    () =>
      Object.entries(quantities)
        .filter(([, qty]) => qty > 0)
        .map(([ticketTypeId, quantity]) => ({ ticketTypeId, quantity })),
    [quantities]
  );

  const rawTotal = useMemo(() => {
    if (!ticketsQuery.data) return 0;
    return ticketsQuery.data.reduce((sum, tier) => sum + tier.price * (quantities[tier.id] || 0), 0);
  }, [ticketsQuery.data, quantities]);

  const promoMutation = useMutation({
    mutationFn: async () => {
      const res = await apiClient.get<ApiResponse<PromoValidation>>(
        `/events/${id}/promos/validate?code=${encodeURIComponent(promoInput.trim())}&subtotal=${rawTotal}`
      );
      return res.data.data;
    },
    onSuccess: (data) => setAppliedPromo(data),
  });

  const discountAmount = appliedPromo?.valid ? appliedPromo.estimatedDiscount : 0;
  const estimatedTotal = Math.max(0, rawTotal - discountAmount);

  const bookAndPayMutation = useMutation({
    mutationFn: async () => {
      setBookingError(null);
      const bookingIdemKey = crypto.randomUUID();
      const bookingRes = await apiClient.post<ApiResponse<BookingDetail>>(
        '/bookings',
        {
          eventId: id,
          items: selectedItems,
          promoCode: appliedPromo?.valid ? appliedPromo.code : null,
        },
        { headers: { 'Idempotency-Key': bookingIdemKey } }
      );
      const booking = bookingRes.data.data;

      if (booking.status === 'CONFIRMED' || booking.grossAmount === 0) {
        return { booking, payment: null as Payment | null };
      }

      const paymentIdemKey = crypto.randomUUID();
      const paymentRes = await apiClient.post<ApiResponse<Payment>>(
        '/payments/initialize',
        {
          bookingId: booking.id,
          provider,
          returnUrl: `${window.location.origin}/attendee/bookings`,
        },
        { headers: { 'Idempotency-Key': paymentIdemKey } }
      );
      return { booking, payment: paymentRes.data.data };
    },
    onSuccess: ({ payment }) => {
      if (!payment) {
        navigate('/attendee/tickets');
        return;
      }
      if (payment.provider === 'SANDBOX') {
        navigate(`/checkout/sandbox?ref=${encodeURIComponent(payment.paymentReference)}&booking=${encodeURIComponent(payment.bookingReference)}`);
        return;
      }
      if (payment.checkoutUrl) {
        window.location.href = payment.checkoutUrl;
        return;
      }
      navigate('/attendee/bookings');
    },
    onError: (err) => setBookingError(getApiErrorMessage(err)),
  });

  if (eventQuery.isLoading) return <LoadingState label="Loading event details..." />;
  if (eventQuery.isError || !eventQuery.data) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <ErrorState message={getApiErrorMessage(eventQuery.error, 'Event could not be found')} />
      </div>
    );
  }

  const event = eventQuery.data;
  const apiBase = import.meta.env.VITE_API_BASE_URL || '/api/v1';

  return (
    <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
      <div className="grid gap-8 lg:grid-cols-3">
        <div className="space-y-8 lg:col-span-2">
          <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white">
            <div className="h-64 bg-gradient-to-br from-indigo-700 to-slate-900 sm:h-80">
              {event.coverImageUrl ? (
                <img src={event.coverImageUrl} alt={event.title} className="h-full w-full object-cover" />
              ) : (
                <div className="flex h-full items-center justify-center text-lg font-semibold text-indigo-100">
                  {event.category.name}
                </div>
              )}
            </div>
            <div className="p-6 sm:p-8">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                    {event.category.name}
                  </span>
                  <StatusBadge status={event.status} />
                  <Link
                    to={`/organizers/${event.organizerId}`}
                    className="text-xs font-semibold text-indigo-600 hover:underline"
                  >
                    By {event.organizerName}
                  </Link>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {user?.id !== event.organizerId && (
                    <button
                      type="button"
                      onClick={() => {
                        if (!isAuthenticated) {
                          navigate('/login', { state: { from: `/events/${event.id}` } });
                          return;
                        }
                        setChatTarget({
                          organizerId: event.organizerId,
                          recipientName: event.organizerName,
                          recipientRoleLabel: 'Organizer',
                          eventId: event.id,
                          subject: event.title,
                        });
                      }}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-indigo-700"
                    >
                      <MessageCircle className="h-3.5 w-3.5" /> Chat with Organizer
                    </button>
                  )}

                  <button
                    type="button"
                    onClick={() => {
                      if (!isAuthenticated) {
                        navigate('/login', { state: { from: `/events/${event.id}` } });
                        return;
                      }
                      followMutation.mutate(Boolean(followStatsQuery.data?.following));
                    }}
                    className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-semibold transition ${
                      followStatsQuery.data?.following
                        ? 'border-emerald-300 bg-emerald-50 text-emerald-700'
                        : 'border-slate-200 text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    {followStatsQuery.data?.following ? <UserCheck className="h-3.5 w-3.5" /> : <UserPlus className="h-3.5 w-3.5" />}
                    <span>
                      {followStatsQuery.data?.following ? 'Following' : 'Follow'} ({followStatsQuery.data?.followersCount ?? 0})
                    </span>
                  </button>
                </div>
              </div>

              <h1 className="mt-4 text-3xl font-extrabold tracking-tight text-slate-900">{event.title}</h1>

              <div className="mt-4 flex flex-wrap gap-2">
                <a
                  href={`${apiBase}/events/${event.id}/calendar.ics`}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  <CalendarPlus className="h-3.5 w-3.5 text-indigo-600" /> Download .ics Calendar
                </a>
                <a
                  href={toGoogleCalendarUrl(event)}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  <Calendar className="h-3.5 w-3.5 text-indigo-600" /> Add to Google Calendar
                </a>
                <a
                  href={toOutlookCalendarUrl(event)}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  <Calendar className="h-3.5 w-3.5 text-indigo-600" /> Outlook Calendar
                </a>
              </div>

              {enterpriseQuery.data && (
                <div className="mt-4 flex flex-wrap items-center gap-2 text-xs">
                  <span className="inline-flex items-center gap-1 rounded-full bg-indigo-50 px-2.5 py-1 font-semibold text-indigo-700">
                    <Video className="h-3.5 w-3.5" /> {enterpriseQuery.data.eventFormat.replace('_', ' ')}
                  </span>
                  <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-1 font-semibold uppercase text-slate-700">
                    <Globe className="h-3.5 w-3.5 text-indigo-600" /> {enterpriseQuery.data.eventLanguage}
                  </span>
                  <span className="rounded-full bg-slate-100 px-2.5 py-1 font-semibold text-slate-700">
                    {enterpriseQuery.data.ageRestriction.replace('_', ' ')}
                  </span>
                  {enterpriseQuery.data.dressCode && (
                    <span className="rounded-full bg-slate-100 px-2.5 py-1 font-medium text-slate-700">
                      Dress: {enterpriseQuery.data.dressCode}
                    </span>
                  )}
                  <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-1 font-medium text-slate-600">
                    <Eye className="h-3.5 w-3.5" /> {enterpriseQuery.data.viewsCount} views
                  </span>
                  {(() => {
                    const cd = getEventCountdown(event.startAt, event.endAt);
                    return cd.label ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2.5 py-1 font-semibold text-amber-900">
                        <Sparkles className="h-3 w-3" /> {cd.label}
                      </span>
                    ) : null;
                  })()}
                </div>
              )}

              {enterpriseQuery.data && enterpriseQuery.data.eventFormat !== 'IN_PERSON' && (
                <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50/70 p-4 text-xs">
                  <div>
                    <p className="font-bold text-emerald-950">
                      Live Virtual Access ({enterpriseQuery.data.streamPlatform || 'Online Stream'})
                    </p>
                    <p className="text-emerald-800">
                      {enterpriseQuery.data.hasStreamAccess
                        ? 'Your verified ticket unlocks instant access to the live broadcast.'
                        : 'Reserve/confirm a ticket to unlock the encrypted live stream join URL.'}
                    </p>
                  </div>
                  {enterpriseQuery.data.hasStreamAccess && enterpriseQuery.data.streamUrl ? (
                    <a
                      href={enterpriseQuery.data.streamUrl}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-4 py-2 font-semibold text-white hover:bg-emerald-700"
                    >
                      <Video className="h-4 w-4" /> Join Live Stream
                    </a>
                  ) : (
                    <span className="inline-flex items-center gap-1 rounded-lg border border-emerald-300 bg-white px-3 py-1.5 font-semibold text-emerald-900">
                      <Lock className="h-3.5 w-3.5" /> Ticket Required
                    </span>
                  )}
                </div>
              )}

              <div className="mt-5 grid gap-3 rounded-xl bg-slate-50 p-4 text-sm text-slate-700 sm:grid-cols-2">
                <div className="flex items-start gap-2.5">
                  <Calendar className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">Starts</p>
                    <p>{formatEventDate(event.startAt, event.timezone)} ({event.timezone})</p>
                    <p className="text-xs text-slate-500">
                      Your local time: {formatEventDate(event.startAt, Intl.DateTimeFormat().resolvedOptions().timeZone)}
                    </p>
                  </div>
                </div>
                <div className="flex items-start gap-2.5">
                  <Clock className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">Ends</p>
                    <p>{formatEventDate(event.endAt, event.timezone)}</p>
                  </div>
                </div>
                <div className="flex items-start gap-2.5">
                  <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">{event.venue.name}</p>
                    <p>{event.venue.addressLine}, {event.venue.city}, {event.venue.country}</p>
                  </div>
                </div>
                <div className="flex items-start gap-2.5">
                  <Users className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">Capacity</p>
                    <p>{event.totalCapacity} total seats</p>
                  </div>
                </div>
              </div>

              <div className="mt-6">
                <h2 className="text-lg font-bold text-slate-900">About this event</h2>
                <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                  {event.description}
                </p>
                {enterpriseQuery.data && enterpriseQuery.data.tags.length > 0 && (
                  <div className="mt-4 flex flex-wrap gap-1.5">
                    {enterpriseQuery.data.tags.map((tag) => (
                      <Link
                        key={tag}
                        to={`/events?q=${encodeURIComponent(tag)}`}
                        className="rounded-full border border-slate-200 bg-slate-50 px-2.5 py-0.5 text-xs font-medium text-indigo-700 hover:bg-indigo-50"
                      >
                        #{tag}
                      </Link>
                    ))}
                  </div>
                )}
                {enterpriseQuery.data?.accessibilityNotes && (
                  <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-xs text-slate-700">
                    <strong className="text-slate-900">Accessibility &amp; Venue Accommodations: </strong>
                    {enterpriseQuery.data.accessibilityNotes}
                  </div>
                )}
                {enterpriseQuery.data?.refundPolicy && (
                  <div className="mt-3 rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-xs text-slate-700">
                    <strong className="text-slate-900">Refund &amp; Cancellation Policy: </strong>
                    {enterpriseQuery.data.refundPolicy}
                  </div>
                )}
              </div>

              <div className="mt-6 grid grid-cols-2 gap-2 border-t border-slate-200 pt-5 sm:grid-cols-4">
                <button
                  type="button"
                  disabled={likeMutation.isPending}
                  onClick={() => {
                    if (!isAuthenticated) {
                      navigate('/login', { state: { from: `/events/${event.id}` } });
                      return;
                    }
                    likeMutation.mutate();
                  }}
                  className={`inline-flex items-center justify-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold transition ${
                    interactionsQuery.data?.likedByMe
                      ? 'border-rose-300 bg-rose-50 text-rose-700'
                      : 'border-slate-200 text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  <Heart className={`h-4 w-4 ${interactionsQuery.data?.likedByMe ? 'fill-current' : ''}`} />
                  <span>
                    {interactionsQuery.data?.likedByMe ? 'Liked' : 'Like'} ({interactionsQuery.data?.likesCount ?? 0})
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => document.getElementById('comments')?.scrollIntoView({ behavior: 'smooth' })}
                  className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50"
                >
                  <MessageCircle className="h-4 w-4 text-indigo-600" />
                  <span>Comment ({interactionsQuery.data?.commentsCount ?? 0})</span>
                </button>

                <button
                  type="button"
                  onClick={() => setShareOpen(true)}
                  className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50"
                >
                  <Share2 className="h-4 w-4 text-indigo-600" />
                  <span>Share ({interactionsQuery.data?.sharesCount ?? 0})</span>
                </button>

                <button
                  type="button"
                  disabled={saveMutation.isPending}
                  onClick={() => {
                    if (!isAuthenticated) {
                      navigate('/login', { state: { from: `/events/${event.id}` } });
                      return;
                    }
                    saveMutation.mutate();
                  }}
                  className={`inline-flex items-center justify-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold transition ${
                    interactionsQuery.data?.savedByMe
                      ? 'border-indigo-300 bg-indigo-50 text-indigo-700'
                      : 'border-slate-200 text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  <Bookmark className={`h-4 w-4 ${interactionsQuery.data?.savedByMe ? 'fill-current' : ''}`} />
                  <span>
                    {interactionsQuery.data?.savedByMe ? 'Saved' : 'Save'} ({interactionsQuery.data?.savesCount ?? 0})
                  </span>
                </button>
              </div>
            </div>
          </div>

          {announcementsQuery.data && announcementsQuery.data.length > 0 && (
            <div className="rounded-2xl border border-amber-200 bg-amber-50/70 p-6">
              <h2 className="flex items-center gap-2 text-lg font-bold text-amber-950">
                <Megaphone className="h-5 w-5 text-amber-600" /> Organizer Updates &amp; Announcements
              </h2>
              <div className="mt-3 space-y-3">
                {announcementsQuery.data.map((ann) => (
                  <div key={ann.id} className="rounded-xl bg-white p-4 shadow-2xs">
                    <div className="flex items-center justify-between gap-2">
                      <p className="text-sm font-bold text-slate-900">{ann.title}</p>
                      <span className="text-xs text-slate-500">{formatEventDate(ann.createdAt, event.timezone)}</span>
                    </div>
                    <p className="mt-1 text-sm text-slate-700">{ann.message}</p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {sessionsQuery.data && sessionsQuery.data.length > 0 && (
            <div className="rounded-2xl border border-slate-200 bg-white p-6">
              <h2 className="text-lg font-bold text-slate-900">Event Schedule &amp; Agenda</h2>
              <div className="mt-4 space-y-3 border-l-2 border-indigo-200 pl-4">
                {sessionsQuery.data.map((session) => (
                  <div key={session.id} className="relative rounded-xl border border-slate-100 bg-slate-50 p-4">
                    <p className="text-xs font-semibold text-indigo-600">
                      {formatEventDate(session.startAt, event.timezone)} – {formatEventDate(session.endAt, event.timezone)}
                      {session.roomOrStage ? ` · ${session.roomOrStage}` : ''}
                    </p>
                    <p className="mt-1 text-sm font-bold text-slate-900">{session.title}</p>
                    {session.speakerName && <p className="text-xs text-slate-600">Speaker: {session.speakerName}</p>}
                  </div>
                ))}
              </div>
            </div>
          )}

          {faqsQuery.data && faqsQuery.data.length > 0 && (
            <div className="rounded-2xl border border-slate-200 bg-white p-6">
              <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
                <HelpCircle className="h-5 w-5 text-indigo-600" /> Frequently Asked Questions
              </h2>
              <div className="mt-4 divide-y divide-slate-100">
                {faqsQuery.data.map((faq) => {
                  const isOpen = openFaqId === faq.id;
                  return (
                    <div key={faq.id} className="py-3">
                      <button
                        type="button"
                        onClick={() => setOpenFaqId(isOpen ? null : faq.id)}
                        className="flex w-full items-center justify-between text-left text-sm font-semibold text-slate-900"
                      >
                        <span>{faq.question}</span>
                        <ChevronDown className={`h-4 w-4 text-slate-500 transition ${isOpen ? 'rotate-180' : ''}`} />
                      </button>
                      {isOpen && <p className="mt-2 text-sm text-slate-600">{faq.answer}</p>}
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          <EventCommentsSection
            eventId={event.id}
            eventTimezone={event.timezone}
            organizerId={event.organizerId}
          />

          {enterpriseQuery.data && (
            <EventEnterpriseSections
              eventId={event.id}
              eventTitle={event.title}
              enterprise={enterpriseQuery.data}
              onStartChat={(t) => setChatTarget(t)}
            />
          )}

          <div className="rounded-2xl border border-slate-200 bg-white p-6">
            <h2 className="text-lg font-bold text-slate-900">Attendee Reviews</h2>
            {reviewsQuery.isLoading ? (
              <LoadingState label="Loading reviews..." />
            ) : reviewsQuery.isError || !reviewsQuery.data || reviewsQuery.data.content.length === 0 ? (
              <div className="mt-3">
                <EmptyState
                  title="No reviews yet"
                  description="Verified attendees can submit ratings and feedback after booking confirmation."
                />
              </div>
            ) : (
              <div className="mt-4 space-y-4">
                {reviewsQuery.data.content.map((rev) => (
                  <div key={rev.id} className="rounded-xl border border-slate-100 bg-slate-50 p-4">
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-semibold text-slate-900">{rev.attendeeName}</span>
                      <span className="inline-flex items-center gap-1 text-xs font-bold text-amber-600">
                        <Star className="h-3.5 w-3.5 fill-current" /> {rev.rating}/5
                      </span>
                    </div>
                    {rev.comment && <p className="mt-1.5 text-sm text-slate-700">{rev.comment}</p>}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        <aside className="lg:col-span-1">
          <div className="sticky top-24 rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
            <div className="flex items-center gap-2">
              <Ticket className="h-5 w-5 text-indigo-600" />
              <h2 className="text-lg font-bold text-slate-900">Select Tickets</h2>
            </div>

            {waitlistMsg && (
              <p className="mt-3 rounded-lg bg-indigo-50 p-2.5 text-xs font-medium text-indigo-800">{waitlistMsg}</p>
            )}

            {ticketsQuery.isLoading ? (
              <LoadingState label="Loading tickets..." />
            ) : ticketsQuery.isError ? (
              <ErrorState message={getApiErrorMessage(ticketsQuery.error)} />
            ) : !ticketsQuery.data || ticketsQuery.data.length === 0 ? (
              <p className="mt-4 text-sm text-slate-500">No active ticket tiers are currently on sale.</p>
            ) : (
              <div className="mt-4 space-y-3">
                {ticketsQuery.data.map((tier) => {
                  const qty = quantities[tier.id] || 0;
                  const maxAllowed = Math.min(tier.maxPerOrder, tier.availableQuantity);
                  const soldOut = tier.availableQuantity <= 0;
                  return (
                    <div key={tier.id} className="rounded-xl border border-slate-200 p-3.5">
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <p className="text-sm font-bold text-slate-900">{tier.name}</p>
                          <p className="text-xs text-slate-500">{tier.categoryType.replace('_', ' ')}</p>
                        </div>
                        <p className="text-sm font-bold text-indigo-600">
                          {formatCurrency(tier.price, tier.currency)}
                        </p>
                      </div>
                      {tier.description && <p className="mt-1 text-xs text-slate-600">{tier.description}</p>}
                      <div className="mt-3 flex items-center justify-between text-xs text-slate-500">
                        <span>{soldOut ? 'Sold out' : `${tier.availableQuantity} remaining`}</span>
                        {soldOut ? (
                          <button
                            type="button"
                            onClick={() => {
                              if (!isAuthenticated) {
                                navigate('/login', { state: { from: `/events/${event.id}` } });
                                return;
                              }
                              waitlistMutation.mutate(tier.id);
                            }}
                            className="rounded-lg bg-amber-100 px-2.5 py-1 font-semibold text-amber-900 hover:bg-amber-200"
                          >
                            Join Waitlist
                          </button>
                        ) : (
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              disabled={qty <= 0}
                              onClick={() => setQuantities((p) => ({ ...p, [tier.id]: Math.max(0, qty - 1) }))}
                              className="h-7 w-7 rounded-md border border-slate-300 font-bold text-slate-700 disabled:opacity-40"
                            >
                              -
                            </button>
                            <span className="w-5 text-center text-sm font-semibold text-slate-900">{qty}</span>
                            <button
                              type="button"
                              disabled={qty >= maxAllowed}
                              onClick={() => setQuantities((p) => ({ ...p, [tier.id]: Math.min(maxAllowed, qty + 1) }))}
                              className="h-7 w-7 rounded-md border border-slate-300 font-bold text-slate-700 disabled:opacity-40"
                            >
                              +
                            </button>
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })}

                {rawTotal > 0 && (
                  <div className="space-y-2 pt-2">
                    <label className="flex items-center gap-1 text-xs font-semibold uppercase tracking-wider text-slate-500">
                      <Percent className="h-3.5 w-3.5" /> Promo Code
                    </label>
                    <div className="flex gap-2">
                      <input
                        type="text"
                        value={promoInput}
                        onChange={(e) => setPromoInput(e.target.value)}
                        placeholder="Enter coupon"
                        className="flex-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs uppercase focus:border-indigo-500 focus:outline-none"
                      />
                      <button
                        type="button"
                        disabled={!promoInput.trim() || promoMutation.isPending}
                        onClick={() => promoMutation.mutate()}
                        className="rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100 disabled:opacity-50"
                      >
                        Apply
                      </button>
                    </div>
                    {appliedPromo && (
                      <p className={`text-xs font-medium ${appliedPromo.valid ? 'text-emerald-700' : 'text-rose-600'}`}>
                        {appliedPromo.message}
                        {appliedPromo.valid && ` (-${formatCurrency(discountAmount, event.currency)})`}
                      </p>
                    )}
                  </div>
                )}

                {estimatedTotal > 0 && (
                  <div className="pt-2">
                    <label className="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                      Payment Method
                    </label>
                    <select
                      value={provider}
                      onChange={(e) => setProvider(e.target.value as PaymentProviderType)}
                      className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                    >
                      <option value="SANDBOX">Sandbox Checkout (Dev/Test)</option>
                      <option value="CHAPA">Chapa (ETB / Cards / Mobile)</option>
                      <option value="TELEBIRR">Telebirr</option>
                    </select>
                  </div>
                )}

                <div className="border-t border-slate-200 pt-4">
                  <div className="flex items-center justify-between text-sm">
                    <span className="font-medium text-slate-600">Estimated Total</span>
                    <div className="text-right">
                      <span className="text-lg font-extrabold text-slate-900">
                        {formatCurrency(estimatedTotal, event.currency)}
                      </span>
                      {estimatedTotal > 0 && prefs && (() => {
                        const conv = convertCurrencyAmount(estimatedTotal, event.currency, prefs.displayCurrency);
                        return conv !== null ? (
                          <span className="block text-xs text-slate-500">
                            &approx; {formatCurrency(conv, prefs.displayCurrency)}
                          </span>
                        ) : null;
                      })()}
                    </div>
                  </div>

                  {bookingError && (
                    <p className="mt-2 rounded-lg bg-rose-50 p-2.5 text-xs font-medium text-rose-700">
                      {bookingError}
                    </p>
                  )}

                  {isAuthenticated ? (
                    <button
                      type="button"
                      disabled={selectedItems.length === 0 || bookAndPayMutation.isPending}
                      onClick={() => bookAndPayMutation.mutate()}
                      className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-3 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
                    >
                      <CreditCard className="h-4 w-4" />
                      <span>
                        {bookAndPayMutation.isPending
                          ? 'Reserving tickets...'
                          : estimatedTotal === 0
                            ? 'Confirm Free Booking'
                            : 'Reserve & Proceed to Payment'}
                      </span>
                    </button>
                  ) : (
                    <Link
                      to="/login"
                      state={{ from: `/events/${event.id}` }}
                      className="mt-4 block w-full rounded-xl bg-indigo-600 px-4 py-3 text-center text-sm font-semibold text-white hover:bg-indigo-700"
                    >
                      Sign In to Book Tickets
                    </Link>
                  )}

                  <p className="mt-3 flex items-center justify-center gap-1.5 text-xs text-slate-500">
                    <ShieldCheck className="h-3.5 w-3.5 text-emerald-600" />
                    Server-verified inventory &amp; unique QR delivery
                  </p>
                </div>
              </div>
            )}
          </div>
        </aside>
      </div>

      {shareOpen && (
        <EventShareModal
          eventId={event.id}
          eventTitle={event.title}
          onClose={() => setShareOpen(false)}
          onShared={(updated) => {
            queryClient.setQueryData(['events', id, 'interactions', isAuthenticated], updated);
          }}
        />
      )}

      <QuickChatDrawer target={chatTarget} onClose={() => setChatTarget(null)} />
    </div>
  );
}
