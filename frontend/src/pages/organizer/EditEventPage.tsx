import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, Category, EventDetail, PagedResponse, Venue } from '../../types/api';
import { ErrorState, LoadingState } from '../../components/ui/Feedback';
import { ImageUploadField } from '../../components/ui/ImageUploadField';

function toLocalInputValue(iso: string) {
  if (!iso) return '';
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function EditEventPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const navigate = useNavigate();

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [coverImageUrl, setCoverImageUrl] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [venueId, setVenueId] = useState('');
  const [startAt, setStartAt] = useState('');
  const [endAt, setEndAt] = useState('');
  const [registrationDeadline, setRegistrationDeadline] = useState('');
  const [timezone, setTimezone] = useState('Africa/Addis_Ababa');
  const [totalCapacity, setTotalCapacity] = useState(100);
  const [currency, setCurrency] = useState('ETB');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const eventQuery = useQuery({
    queryKey: ['organizer', 'event-detail', eventId],
    enabled: Boolean(eventId),
    queryFn: async () => (await apiClient.get<ApiResponse<EventDetail>>(`/organizer/events/${eventId}`)).data.data,
  });

  const categoriesQuery = useQuery({
    queryKey: ['categories', 'active'],
    queryFn: async () => (await apiClient.get<ApiResponse<Category[]>>('/categories')).data.data,
  });

  const venuesQuery = useQuery({
    queryKey: ['venues'],
    queryFn: async () => (await apiClient.get<ApiResponse<PagedResponse<Venue>>>('/venues?size=50')).data.data.content,
  });

  useEffect(() => {
    if (eventQuery.data) {
      const ev = eventQuery.data;
      setTitle(ev.title);
      setDescription(ev.description);
      setCoverImageUrl(ev.coverImageUrl || '');
      setCategoryId(ev.category.id);
      setVenueId(ev.venue.id);
      setStartAt(toLocalInputValue(ev.startAt));
      setEndAt(toLocalInputValue(ev.endAt));
      setRegistrationDeadline(toLocalInputValue(ev.registrationDeadline));
      setTimezone(ev.timezone);
      setTotalCapacity(ev.totalCapacity);
      setCurrency(ev.currency);
    }
  }, [eventQuery.data]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSaving(true);
    try {
      await apiClient.put(`/organizer/events/${eventId}`, {
        title,
        description,
        coverImageUrl: coverImageUrl || null,
        categoryId,
        venueId,
        startAt: new Date(startAt).toISOString(),
        endAt: new Date(endAt).toISOString(),
        registrationDeadline: new Date(registrationDeadline).toISOString(),
        timezone,
        totalCapacity: Number(totalCapacity),
        currency,
      });
      navigate('/organizer/events');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  if (eventQuery.isLoading) return <LoadingState label="Loading event details..." />;
  if (eventQuery.isError) return <ErrorState message={getApiErrorMessage(eventQuery.error)} />;

  return (
    <div className="space-y-6">
      <div>
        <Link to="/organizer/events" className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600">
          <ArrowLeft className="h-3.5 w-3.5" /> Back to Manage Events
        </Link>
        <h1 className="mt-1 text-2xl font-bold text-slate-900">Edit Event</h1>
        <p className="text-sm text-slate-600">Update event details, cover image, schedule, or venue capacity.</p>
      </div>

      {errorMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errorMsg}</div>}

      <form onSubmit={handleSubmit} className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6">
        <div className="grid gap-4 sm:grid-cols-2">
          <div className="sm:col-span-2">
            <label className="block text-sm font-medium text-slate-700">Event Title</label>
            <input required minLength={3} value={title} onChange={(e) => setTitle(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <div className="sm:col-span-2">
            <label className="block text-sm font-medium text-slate-700">Description</label>
            <textarea required minLength={10} rows={4} value={description} onChange={(e) => setDescription(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Category</label>
            <select required value={categoryId} onChange={(e) => setCategoryId(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
              {categoriesQuery.data?.map((c) => (
                <option key={c.id} value={c.id}>{c.name}</option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Venue</label>
            <select required value={venueId} onChange={(e) => setVenueId(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
              {venuesQuery.data?.map((v) => (
                <option key={v.id} value={v.id}>{v.name} ({v.city}, cap {v.capacity})</option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Start Date &amp; Time</label>
            <input type="datetime-local" required value={startAt} onChange={(e) => setStartAt(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">End Date &amp; Time</label>
            <input type="datetime-local" required value={endAt} onChange={(e) => setEndAt(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Registration Deadline</label>
            <input type="datetime-local" required value={registrationDeadline} onChange={(e) => setRegistrationDeadline(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Timezone</label>
            <input required value={timezone} onChange={(e) => setTimezone(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Total Capacity</label>
            <input type="number" min={1} required value={totalCapacity} onChange={(e) => setTotalCapacity(Number(e.target.value))} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Currency</label>
            <select value={currency} onChange={(e) => setCurrency(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
              <option value="ETB">ETB</option>
              <option value="USD">USD</option>
            </select>
          </div>

          <div className="sm:col-span-2">
            <ImageUploadField label="Cover Image (Upload or URL)" value={coverImageUrl} onChange={setCoverImageUrl} />
          </div>
        </div>

        <button type="submit" disabled={saving} className="rounded-xl bg-indigo-600 px-6 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50">
          {saving ? 'Saving Changes...' : 'Save Event Changes'}
        </button>
      </form>
    </div>
  );
}
