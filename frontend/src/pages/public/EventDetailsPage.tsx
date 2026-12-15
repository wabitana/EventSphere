import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Calendar, Clock, CreditCard, MapPin, ShieldCheck, Star, Ticket, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import { useAuth } from '../../context/AuthContext';
import type {
  ApiResponse,
  BookingDetail,
  EventDetail,
  PagedResponse,
  Payment,
  PaymentProviderType,
  ReviewItem,
  TicketType,
} from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatusBadge } from '../../components/ui/Feedback';

export function EventDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();

  const [quantities, setQuantities] = useState<Record<string, number>>({});
  const [provider, setProvider] = useState<PaymentProviderType>('SANDBOX');
  const [bookingError, setBookingError] = useState<string | null>(null);

  const eventQuery = useQuery({
    queryKey: ['event', id],
    enabled: Boolean(id),
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<EventDetail>>(`/events/${id}`);
      return res.data.data;
    },
  });

  const ticketsQuery = useQuery({
    queryKey: ['event', id, 'tickets'],
    enabled: Boolean(id),
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<TicketType[]>>(`/events/${id}/tickets`);
      return res.data.data;
    },
  });

  const reviewsQuery = useQuery({
    queryKey: ['reviews', 'event', id],
    enabled: Boolean(id),
    retry: false,
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<ReviewItem>>>(`/reviews/event/${id}?size=5`);
      return res.data.data;
    },
  });

  const selectedItems = useMemo(
    () =>
      Object.entries(quantities)
        .filter(([, qty]) => qty > 0)
        .map(([ticketTypeId, quantity]) => ({ ticketTypeId, quantity })),
    [quantities]
  );

  const estimatedTotal = useMemo(() => {
    if (!ticketsQuery.data) return 0;
    return ticketsQuery.data.reduce((sum, tier) => {
      const qty = quantities[tier.id] || 0;
      return sum + tier.price * qty;
    }, 0);
  }, [ticketsQuery.data, quantities]);

  const bookAndPayMutation = useMutation({
    mutationFn: async () => {
      setBookingError(null);
      const bookingIdemKey = crypto.randomUUID();
      const bookingRes = await apiClient.post<ApiResponse<BookingDetail>>(
        '/bookings',
        { eventId: id, items: selectedItems },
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
    onError: (err) => {
      setBookingError(getApiErrorMessage(err));
    },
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
              <div className="flex flex-wrap items-center gap-2">
                <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                  {event.category.name}
                </span>
                <StatusBadge status={event.status} />
                <span className="text-xs text-slate-500">Organized by {event.organizerName}</span>
              </div>

              <h1 className="mt-4 text-3xl font-extrabold tracking-tight text-slate-900">{event.title}</h1>

              <div className="mt-5 grid gap-3 rounded-xl bg-slate-50 p-4 text-sm text-slate-700 sm:grid-cols-2">
                <div className="flex items-start gap-2.5">
                  <Calendar className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">Starts</p>
                    <p>{formatEventDate(event.startAt, event.timezone)} ({event.timezone})</p>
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
              </div>
            </div>
          </div>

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
                      {tier.description && (
                        <p className="mt-1 text-xs text-slate-600">{tier.description}</p>
                      )}
                      <div className="mt-3 flex items-center justify-between text-xs text-slate-500">
                        <span>{tier.availableQuantity} remaining</span>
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
                      </div>
                    </div>
                  );
                })}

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
                    <span className="text-lg font-extrabold text-slate-900">
                      {formatCurrency(estimatedTotal, event.currency)}
                    </span>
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
    </div>
  );
}
