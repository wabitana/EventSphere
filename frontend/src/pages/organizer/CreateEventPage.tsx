import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, Category, EventDetail, PagedResponse, Venue } from '../../types/api';

export function CreateEventPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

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
  const [submitting, setSubmitting] = useState(false);

  const [showVenueModal, setShowVenueModal] = useState(false);
  const [vName, setVName] = useState('');
  const [vAddr, setVAddr] = useState('');
  const [vCity, setVCity] = useState('Addis Ababa');
  const [vCountry, setVCountry] = useState('Ethiopia');
  const [vCapacity, setVCapacity] = useState(500);
  const [vTimezone, setVTimezone] = useState('Africa/Addis_Ababa');

  const categoriesQuery = useQuery({
    queryKey: ['categories', 'active'],
    queryFn: async () => (await apiClient.get<ApiResponse<Category[]>>('/categories')).data.data,
  });

  const venuesQuery = useQuery({
    queryKey: ['venues'],
    queryFn: async () => (await apiClient.get<ApiResponse<PagedResponse<Venue>>>('/venues?size=50')).data.data.content,
  });

  const handleCreateVenue = async (e: FormEvent) => {
    e.preventDefault();
    try {
      const res = await apiClient.post<ApiResponse<Venue>>('/venues', {
        name: vName,
        addressLine: vAddr,
        city: vCity,
        country: vCountry,
        capacity: vCapacity,
        timezone: vTimezone,
      });
      await queryClient.invalidateQueries({ queryKey: ['venues'] });
      setVenueId(res.data.data.id);
      setTimezone(res.data.data.timezone);
      setShowVenueModal(false);
      setVName('');
      setVAddr('');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err));
    }
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSubmitting(true);
    try {
      const res = await apiClient.post<ApiResponse<EventDetail>>('/organizer/events', {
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
      navigate(`/organizer/events/${res.data.data.id}/tickets`);
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Create New Event</h1>
        <p className="text-sm text-slate-600">Create a draft event, configure ticket tiers, and submit for approval.</p>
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
              <option value="">Select category...</option>
              {categoriesQuery.data?.map((c) => (
                <option key={c.id} value={c.id}>{c.name}</option>
              ))}
            </select>
          </div>

          <div>
            <div className="flex items-center justify-between">
              <label className="block text-sm font-medium text-slate-700">Venue</label>
              <button type="button" onClick={() => setShowVenueModal(true)} className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600">
                <Plus className="h-3.5 w-3.5" /> Add Venue
              </button>
            </div>
            <select required value={venueId} onChange={(e) => setVenueId(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
              <option value="">Select venue...</option>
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
            <label className="block text-sm font-medium text-slate-700">Event Timezone (IANA)</label>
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
            <label className="block text-sm font-medium text-slate-700">Cover Image URL (optional)</label>
            <input value={coverImageUrl} onChange={(e) => setCoverImageUrl(e.target.value)} placeholder="https://..." className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
        </div>

        <button type="submit" disabled={submitting} className="rounded-xl bg-indigo-600 px-6 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50">
          {submitting ? 'Creating Draft...' : 'Create Draft Event'}
        </button>
      </form>

      {showVenueModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={handleCreateVenue} className="w-full max-w-md space-y-3 rounded-2xl bg-white p-6 shadow-xl">
            <h2 className="text-lg font-bold text-slate-900">Create Venue</h2>
            <input required placeholder="Venue Name" value={vName} onChange={(e) => setVName(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <input required placeholder="Street Address" value={vAddr} onChange={(e) => setVAddr(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <div className="grid grid-cols-2 gap-2">
              <input required placeholder="City" value={vCity} onChange={(e) => setVCity(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
              <input required placeholder="Country" value={vCountry} onChange={(e) => setVCountry(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div className="grid grid-cols-2 gap-2">
              <input type="number" min={1} required placeholder="Capacity" value={vCapacity} onChange={(e) => setVCapacity(Number(e.target.value))} className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
              <input required placeholder="Timezone" value={vTimezone} onChange={(e) => setVTimezone(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setShowVenueModal(false)} className="rounded-lg border border-slate-300 px-4 py-2 text-sm">Cancel</button>
              <button type="submit" className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white">Save Venue</button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
