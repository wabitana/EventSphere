import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Star } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, BookingSummary, PagedResponse, ReviewItem } from '../../types/api';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/Feedback';

export function ReviewsPage() {
  const queryClient = useQueryClient();
  const [eventId, setEventId] = useState('');
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [formErr, setFormErr] = useState<string | null>(null);

  const reviewsQuery = useQuery({
    queryKey: ['reviews', 'me'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<ReviewItem>>>('/reviews/me?size=20');
      return res.data.data;
    },
  });

  const bookingsQuery = useQuery({
    queryKey: ['bookings', 'me', 'for-reviews'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<BookingSummary>>>('/bookings/me?size=50');
      return res.data.data.content.filter((b) => b.status === 'CONFIRMED');
    },
  });

  const submitMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setFormErr(null);
      await apiClient.post('/reviews', { eventId, rating, comment });
    },
    onSuccess: () => {
      setEventId('');
      setComment('');
      void queryClient.invalidateQueries({ queryKey: ['reviews', 'me'] });
    },
    onError: (err) => setFormErr(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Event Reviews</h1>
        <p className="text-sm text-slate-600">Share ratings and feedback for events you booked.</p>
      </div>

      <form onSubmit={(e) => submitMutation.mutate(e)} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="text-base font-bold text-slate-900">Write a Review</h2>
        {formErr && <p className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{formErr}</p>}

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="block text-sm font-medium text-slate-700">Confirmed Event</label>
            <select
              required
              value={eventId}
              onChange={(e) => setEventId(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">Select an event...</option>
              {bookingsQuery.data?.map((b) => (
                <option key={b.id} value={b.eventId}>
                  {b.eventTitle}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">Rating (1-5)</label>
            <select
              value={rating}
              onChange={(e) => setRating(Number(e.target.value))}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              {[5, 4, 3, 2, 1].map((r) => (
                <option key={r} value={r}>
                  {r} Star{r > 1 ? 's' : ''}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700">Comment</label>
          <textarea
            rows={3}
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            placeholder="Share your experience..."
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <button
          type="submit"
          disabled={submitMutation.isPending}
          className="rounded-xl bg-indigo-600 px-5 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          {submitMutation.isPending ? 'Submitting...' : 'Submit Review'}
        </button>
      </form>

      <div>
        <h2 className="mb-4 text-base font-bold text-slate-900">My Submitted Reviews</h2>
        {reviewsQuery.isLoading ? (
          <LoadingState label="Loading reviews..." />
        ) : reviewsQuery.isError ? (
          <ErrorState message={getApiErrorMessage(reviewsQuery.error)} />
        ) : !reviewsQuery.data || reviewsQuery.data.content.length === 0 ? (
          <EmptyState title="No reviews submitted" description="Your published event reviews will appear here." />
        ) : (
          <div className="space-y-3">
            {reviewsQuery.data.content.map((rev) => (
              <div key={rev.id} className="rounded-xl border border-slate-200 bg-white p-4">
                <div className="flex items-center justify-between">
                  <p className="font-bold text-slate-900">{rev.eventTitle}</p>
                  <span className="inline-flex items-center gap-1 text-sm font-semibold text-amber-600">
                    <Star className="h-4 w-4 fill-current" /> {rev.rating}/5
                  </span>
                </div>
                {rev.comment && <p className="mt-1.5 text-sm text-slate-600">{rev.comment}</p>}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
