import { useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Award, BarChart2, CalendarClock, FileDown, Globe, HelpCircle, Megaphone, Percent, Trash2, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type {
  ApiResponse,
  EventAnnouncement,
  EventEnterpriseDetail,
  EventFaq,
  EventSession,
  PromoCode,
  PromoDiscountType,
  WaitlistEntry,
} from '../../types/api';
import { EmptyState, LoadingState, StatusBadge } from '../../components/ui/Feedback';
import { ImageUploadField } from '../../components/ui/ImageUploadField';

export function OrganizerEventExtrasPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const queryClient = useQueryClient();
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const [promoCode, setPromoCode] = useState('');
  const [discountType, setDiscountType] = useState<PromoDiscountType>('PERCENTAGE');
  const [discountValue, setDiscountValue] = useState('15');
  const [maxUses, setMaxUses] = useState(50);
  const [validUntil, setValidUntil] = useState('');

  const [sessionTitle, setSessionTitle] = useState('');
  const [speakerName, setSpeakerName] = useState('');
  const [roomOrStage, setRoomOrStage] = useState('');
  const [sessionStartAt, setSessionStartAt] = useState('');
  const [sessionEndAt, setSessionEndAt] = useState('');

  const [faqQuestion, setFaqQuestion] = useState('');
  const [faqAnswer, setFaqAnswer] = useState('');

  const [annTitle, setAnnTitle] = useState('');
  const [annMessage, setAnnMessage] = useState('');

  const [eventFormat, setEventFormat] = useState('IN_PERSON');
  const [streamPlatform, setStreamPlatform] = useState('ZOOM');
  const [streamUrl, setStreamUrl] = useState('');
  const [eventLanguage, setEventLanguage] = useState('en');
  const [ageRestriction, setAgeRestriction] = useState('ALL_AGES');
  const [dressCode, setDressCode] = useState('');
  const [tags, setTags] = useState('');
  const [refundPolicy, setRefundPolicy] = useState('');
  const [accessibilityNotes, setAccessibilityNotes] = useState('');

  const [sponsorName, setSponsorName] = useState('');
  const [sponsorTier, setSponsorTier] = useState('GOLD');
  const [sponsorLogoUrl, setSponsorLogoUrl] = useState('');
  const [sponsorWebsiteUrl, setSponsorWebsiteUrl] = useState('');
  const [sponsorTagline, setSponsorTagline] = useState('');

  const [pollQuestion, setPollQuestion] = useState('');
  const [pollOptionsText, setPollOptionsText] = useState('Option A\nOption B');

  const [resTitle, setResTitle] = useState('');
  const [resType, setResType] = useState('SLIDES');
  const [resUrl, setResUrl] = useState('');
  const [resDesc, setResDesc] = useState('');
  const [resAttendeeOnly, setResAttendeeOnly] = useState(true);
  const [okMsg, setOkMsg] = useState<string | null>(null);

  const promosQuery = useQuery({
    queryKey: ['organizer', 'promos', eventId],
    enabled: Boolean(eventId),
    queryFn: async () => (await apiClient.get<ApiResponse<PromoCode[]>>(`/organizer/events/${eventId}/promos`)).data.data,
  });

  const sessionsQuery = useQuery({
    queryKey: ['events', eventId, 'sessions'],
    enabled: Boolean(eventId),
    queryFn: async () => (await apiClient.get<ApiResponse<EventSession[]>>(`/events/${eventId}/sessions`)).data.data,
  });

  const faqsQuery = useQuery({
    queryKey: ['events', eventId, 'faqs'],
    enabled: Boolean(eventId),
    queryFn: async () => (await apiClient.get<ApiResponse<EventFaq[]>>(`/events/${eventId}/faqs`)).data.data,
  });

  const announcementsQuery = useQuery({
    queryKey: ['events', eventId, 'announcements'],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<EventAnnouncement[]>>(`/events/${eventId}/announcements`)).data.data,
  });

  const waitlistQuery = useQuery({
    queryKey: ['organizer', 'waitlist', eventId],
    enabled: Boolean(eventId),
    queryFn: async () => (await apiClient.get<ApiResponse<WaitlistEntry[]>>(`/organizer/events/${eventId}/waitlist`)).data.data,
  });

  const enterpriseQuery = useQuery({
    queryKey: ['events', eventId, 'enterprise'],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<EventEnterpriseDetail>>(`/events/${eventId}/enterprise`)).data.data,
  });

  useEffect(() => {
    const ent = enterpriseQuery.data;
    if (!ent) return;
    setEventFormat(ent.eventFormat || 'IN_PERSON');
    setStreamPlatform(ent.streamPlatform || 'ZOOM');
    setStreamUrl(ent.streamUrl || '');
    setEventLanguage(ent.eventLanguage || 'en');
    setAgeRestriction(ent.ageRestriction || 'ALL_AGES');
    setDressCode(ent.dressCode || '');
    setTags(ent.tags.join(', '));
    setRefundPolicy(ent.refundPolicy || '');
    setAccessibilityNotes(ent.accessibilityNotes || '');
  }, [enterpriseQuery.data]);

  const updateMetaMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      setOkMsg(null);
      await apiClient.put(`/organizer/events/${eventId}/enterprise`, {
        eventFormat,
        streamPlatform,
        streamUrl: streamUrl || null,
        eventLanguage,
        ageRestriction,
        dressCode: dressCode || null,
        tags: tags || null,
        refundPolicy: refundPolicy || null,
        accessibilityNotes: accessibilityNotes || null,
      });
    },
    onSuccess: () => {
      setOkMsg('International format, hybrid stream, language & accessibility settings saved.');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const addSponsorMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/sponsors`, {
        name: sponsorName,
        tier: sponsorTier,
        logoUrl: sponsorLogoUrl || null,
        websiteUrl: sponsorWebsiteUrl || null,
        tagline: sponsorTagline || null,
        sortOrder: (enterpriseQuery.data?.sponsors.length ?? 0) + 1,
      });
    },
    onSuccess: () => {
      setSponsorName('');
      setSponsorLogoUrl('');
      setSponsorWebsiteUrl('');
      setSponsorTagline('');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const deleteSponsorMutation = useMutation({
    mutationFn: async (sponsorId: string) => {
      await apiClient.delete(`/organizer/events/${eventId}/sponsors/${sponsorId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] }),
  });

  const addPollMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      const options = pollOptionsText.split('\n').map((s) => s.trim()).filter(Boolean);
      await apiClient.post(`/organizer/events/${eventId}/polls`, {
        question: pollQuestion,
        options,
      });
    },
    onSuccess: () => {
      setPollQuestion('');
      setPollOptionsText('Option A\nOption B');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const togglePollMutation = useMutation({
    mutationFn: async (pollId: string) => {
      await apiClient.patch(`/organizer/events/${eventId}/polls/${pollId}/toggle`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] }),
  });

  const deletePollMutation = useMutation({
    mutationFn: async (pollId: string) => {
      await apiClient.delete(`/organizer/events/${eventId}/polls/${pollId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] }),
  });

  const addResourceMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/resources`, {
        title: resTitle,
        description: resDesc || null,
        resourceType: resType,
        resourceUrl: resUrl,
        attendeeOnly: resAttendeeOnly,
      });
    },
    onSuccess: () => {
      setResTitle('');
      setResUrl('');
      setResDesc('');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const deleteResourceMutation = useMutation({
    mutationFn: async (resId: string) => {
      await apiClient.delete(`/organizer/events/${eventId}/resources/${resId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] }),
  });

  const createPromoMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/promos`, {
        code: promoCode,
        discountType,
        discountValue: Number(discountValue),
        maxUses: Number(maxUses),
        validUntil: validUntil ? new Date(validUntil).toISOString() : null,
      });
    },
    onSuccess: () => {
      setPromoCode('');
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'promos', eventId] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const togglePromoMutation = useMutation({
    mutationFn: async ({ promoId, active }: { promoId: string; active: boolean }) => {
      await apiClient.patch(`/organizer/events/${eventId}/promos/${promoId}/status`, { active });
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['organizer', 'promos', eventId] }),
  });

  const addSessionMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/sessions`, {
        title: sessionTitle,
        speakerName,
        roomOrStage,
        startAt: new Date(sessionStartAt).toISOString(),
        endAt: new Date(sessionEndAt).toISOString(),
      });
    },
    onSuccess: () => {
      setSessionTitle('');
      setSpeakerName('');
      setRoomOrStage('');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'sessions'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const deleteSessionMutation = useMutation({
    mutationFn: async (sessionId: string) => {
      await apiClient.delete(`/organizer/events/${eventId}/sessions/${sessionId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'sessions'] }),
  });

  const addFaqMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/faqs`, {
        question: faqQuestion,
        answer: faqAnswer,
        sortOrder: (faqsQuery.data?.length ?? 0) + 1,
      });
    },
    onSuccess: () => {
      setFaqQuestion('');
      setFaqAnswer('');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'faqs'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  const deleteFaqMutation = useMutation({
    mutationFn: async (faqId: string) => {
      await apiClient.delete(`/organizer/events/${eventId}/faqs/${faqId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'faqs'] }),
  });

  const announceMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setErrMsg(null);
      await apiClient.post(`/organizer/events/${eventId}/announcements`, {
        title: annTitle,
        message: annMessage,
      });
    },
    onSuccess: () => {
      setAnnTitle('');
      setAnnMessage('');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'announcements'] });
    },
    onError: (err) => setErrMsg(getApiErrorMessage(err)),
  });

  return (
    <div className="space-y-8">
      <div>
        <Link to="/organizer/events" className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600 hover:text-indigo-700">
          <ArrowLeft className="h-3.5 w-3.5" /> Back to Manage Events
        </Link>
        <h1 className="mt-1 text-2xl font-bold text-slate-900">Promos, Agenda, FAQs &amp; Broadcasts</h1>
        <p className="text-sm text-slate-600">Engage attendees with discount coupons, schedules, FAQs, announcements, and waitlist insights.</p>
      </div>

      {errMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errMsg}</div>}

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <Percent className="h-4 w-4 text-indigo-600" /> Promo Codes &amp; Coupons
        </h2>
        <form onSubmit={(e) => createPromoMutation.mutate(e)} className="grid gap-3 sm:grid-cols-5">
          <input required value={promoCode} onChange={(e) => setPromoCode(e.target.value)} placeholder="Code (e.g. LAUNCH20)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm uppercase" />
          <select value={discountType} onChange={(e) => setDiscountType(e.target.value as PromoDiscountType)} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
            <option value="PERCENTAGE">Percentage (%)</option>
            <option value="FIXED">Fixed Amount</option>
          </select>
          <input required type="number" step="0.01" min="0.01" value={discountValue} onChange={(e) => setDiscountValue(e.target.value)} placeholder="Value" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input required type="number" min={1} value={maxUses} onChange={(e) => setMaxUses(Number(e.target.value))} placeholder="Max uses" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button type="submit" disabled={createPromoMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
            Create Code
          </button>
          <div className="sm:col-span-5">
            <label className="text-xs text-slate-500">Optional Expiration: </label>
            <input type="datetime-local" value={validUntil} onChange={(e) => setValidUntil(e.target.value)} className="ml-2 rounded-lg border border-slate-300 px-2.5 py-1 text-xs" />
          </div>
        </form>
        {promosQuery.isLoading ? (
          <LoadingState label="Loading promo codes..." />
        ) : !promosQuery.data?.length ? (
          <p className="text-xs text-slate-500">No promo codes created yet.</p>
        ) : (
          <div className="divide-y divide-slate-100 text-sm">
            {promosQuery.data.map((p) => (
              <div key={p.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
                <div>
                  <span className="font-mono font-bold text-indigo-700">{p.code}</span>
                  <span className="ml-2 text-xs text-slate-600">
                    {p.discountType === 'PERCENTAGE' ? `${p.discountValue}% off` : `${p.discountValue} off`} · {p.usedCount}/{p.maxUses} used
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => togglePromoMutation.mutate({ promoId: p.id, active: !p.active })}
                  className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700"
                >
                  {p.active ? 'Deactivate' : 'Activate'}
                </button>
              </div>
            ))}
          </div>
        )}
      </section>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <CalendarClock className="h-4 w-4 text-indigo-600" /> Event Schedule / Sessions
        </h2>
        <form onSubmit={(e) => addSessionMutation.mutate(e)} className="grid gap-3 sm:grid-cols-3">
          <input required value={sessionTitle} onChange={(e) => setSessionTitle(e.target.value)} placeholder="Session title" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input value={speakerName} onChange={(e) => setSpeakerName(e.target.value)} placeholder="Speaker (optional)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input value={roomOrStage} onChange={(e) => setRoomOrStage(e.target.value)} placeholder="Stage / Room (optional)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input required type="datetime-local" value={sessionStartAt} onChange={(e) => setSessionStartAt(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input required type="datetime-local" value={sessionEndAt} onChange={(e) => setSessionEndAt(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button type="submit" disabled={addSessionMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
            Add Session
          </button>
        </form>
        <div className="divide-y divide-slate-100 text-sm">
          {sessionsQuery.data?.map((s) => (
            <div key={s.id} className="flex items-center justify-between gap-2 py-2.5">
              <div>
                <p className="font-semibold text-slate-900">{s.title}</p>
                <p className="text-xs text-slate-500">
                  {formatEventDate(s.startAt)} – {formatEventDate(s.endAt)} {s.speakerName ? `· ${s.speakerName}` : ''} {s.roomOrStage ? `· ${s.roomOrStage}` : ''}
                </p>
              </div>
              <button type="button" onClick={() => deleteSessionMutation.mutate(s.id)} className="text-rose-600 hover:text-rose-700">
                <Trash2 className="h-4 w-4" />
              </button>
            </div>
          ))}
        </div>
      </section>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <HelpCircle className="h-4 w-4 text-indigo-600" /> Event FAQs
        </h2>
        <form onSubmit={(e) => addFaqMutation.mutate(e)} className="space-y-3">
          <input required value={faqQuestion} onChange={(e) => setFaqQuestion(e.target.value)} placeholder="Question" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <textarea required rows={2} value={faqAnswer} onChange={(e) => setFaqAnswer(e.target.value)} placeholder="Answer" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button type="submit" disabled={addFaqMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
            Add FAQ
          </button>
        </form>
        <div className="divide-y divide-slate-100 text-sm">
          {faqsQuery.data?.map((f) => (
            <div key={f.id} className="flex items-start justify-between gap-2 py-2.5">
              <div>
                <p className="font-semibold text-slate-900">{f.question}</p>
                <p className="text-xs text-slate-600">{f.answer}</p>
              </div>
              <button type="button" onClick={() => deleteFaqMutation.mutate(f.id)} className="text-rose-600 hover:text-rose-700">
                <Trash2 className="h-4 w-4" />
              </button>
            </div>
          ))}
        </div>
      </section>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <Megaphone className="h-4 w-4 text-indigo-600" /> Broadcast Attendee Announcement
        </h2>
        <form onSubmit={(e) => announceMutation.mutate(e)} className="space-y-3">
          <input required value={annTitle} onChange={(e) => setAnnTitle(e.target.value)} placeholder="Announcement subject" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <textarea required rows={2} value={annMessage} onChange={(e) => setAnnMessage(e.target.value)} placeholder="Message sent to confirmed attendees & posted on the event page..." className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button type="submit" disabled={announceMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
            Send Announcement
          </button>
        </form>
        <div className="divide-y divide-slate-100 text-sm">
          {announcementsQuery.data?.map((a) => (
            <div key={a.id} className="py-2.5">
              <p className="font-semibold text-slate-900">{a.title}</p>
              <p className="text-xs text-slate-600">{a.message}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <Users className="h-4 w-4 text-indigo-600" /> Event Waitlist ({waitlistQuery.data?.length ?? 0})
        </h2>
        {!waitlistQuery.data?.length ? (
          <EmptyState title="No waitlisted users" description="Attendees who join a sold-out ticket tier waitlist will appear here." />
        ) : (
          <div className="divide-y divide-slate-100 text-xs">
            {waitlistQuery.data.map((w) => (
              <div key={w.id} className="flex items-center justify-between py-2">
                <span>
                  <strong className="text-slate-900">{w.userName}</strong> ({w.userEmail}) · {w.ticketTypeName}
                </span>
                <StatusBadge status={w.notifiedAt ? 'CONFIRMED' : 'PENDING'} />
              </div>
            ))}
          </div>
        )}
      </section>

      {okMsg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">{okMsg}</div>}

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <Globe className="h-4 w-4 text-indigo-600" /> International Format, Hybrid Stream &amp; Compliance
        </h2>
        <form onSubmit={updateMetaMutation.mutate} className="grid gap-3 sm:grid-cols-3">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Event Format</label>
            <select value={eventFormat} onChange={(e) => setEventFormat(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value="IN_PERSON">In-Person</option>
              <option value="VIRTUAL">Virtual Online</option>
              <option value="HYBRID">Hybrid (In-Person + Stream)</option>
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Primary Language</label>
            <select value={eventLanguage} onChange={(e) => setEventLanguage(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value="en">English (en)</option>
              <option value="am">Amharic (am)</option>
              <option value="fr">French (fr)</option>
              <option value="es">Spanish (es)</option>
              <option value="ar">Arabic (ar)</option>
              <option value="de">German (de)</option>
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Age Restriction</label>
            <select value={ageRestriction} onChange={(e) => setAgeRestriction(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value="ALL_AGES">All Ages</option>
              <option value="18_PLUS">18+ Only</option>
              <option value="21_PLUS">21+ Only</option>
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Stream Platform</label>
            <input value={streamPlatform} onChange={(e) => setStreamPlatform(e.target.value)} placeholder="ZOOM / GOOGLE_MEET / YOUTUBE" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="sm:col-span-2">
            <label className="mb-1 block text-xs font-semibold text-slate-600">Live Stream Join URL (Unlocked ONLY for Ticket Holders)</label>
            <input type="url" value={streamUrl} onChange={(e) => setStreamUrl(e.target.value)} placeholder="https://zoom.us/j/..." className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-600">Dress Code</label>
            <input value={dressCode} onChange={(e) => setDressCode(e.target.value)} placeholder="Business Casual / Formal" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="sm:col-span-2">
            <label className="mb-1 block text-xs font-semibold text-slate-600">Discovery Tags (comma-separated)</label>
            <input value={tags} onChange={(e) => setTags(e.target.value)} placeholder="ai, startup, fintech, networking" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <textarea rows={2} value={refundPolicy} onChange={(e) => setRefundPolicy(e.target.value)} placeholder="Refund & cancellation policy (e.g. Full refund up to 48 hours before doors open)..." className="rounded-lg border border-slate-300 px-3 py-2 text-sm sm:col-span-3" />
          <textarea rows={2} value={accessibilityNotes} onChange={(e) => setAccessibilityNotes(e.target.value)} placeholder="Accessibility notes (Wheelchair ramp, live captions, sign language interpreter...)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm sm:col-span-3" />
          <button type="submit" disabled={updateMetaMutation.isPending} className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 sm:w-fit">
            Save International &amp; Stream Settings
          </button>
        </form>
      </section>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <Award className="h-4 w-4 text-amber-500" /> Sponsors &amp; Partners
        </h2>
        <form onSubmit={addSponsorMutation.mutate} className="space-y-3">
          <div className="grid gap-3 sm:grid-cols-3">
            <input required value={sponsorName} onChange={(e) => setSponsorName(e.target.value)} placeholder="Sponsor / Partner Name" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            <select value={sponsorTier} onChange={(e) => setSponsorTier(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value="PLATINUM">PLATINUM</option>
              <option value="GOLD">GOLD</option>
              <option value="SILVER">SILVER</option>
              <option value="MEDIA">MEDIA</option>
              <option value="COMMUNITY">COMMUNITY</option>
            </select>
            <input value={sponsorWebsiteUrl} onChange={(e) => setSponsorWebsiteUrl(e.target.value)} placeholder="https://partner.com" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <input value={sponsorTagline} onChange={(e) => setSponsorTagline(e.target.value)} placeholder="Sponsor tagline or booth note" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <ImageUploadField label="Sponsor Logo (Upload or Link)" value={sponsorLogoUrl} onChange={setSponsorLogoUrl} />
          <button type="submit" disabled={addSponsorMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
            Add Sponsor
          </button>
        </form>
        <div className="divide-y divide-slate-100 text-sm">
          {enterpriseQuery.data?.sponsors.map((sp) => (
            <div key={sp.id} className="flex items-center justify-between py-2.5">
              <span><strong>{sp.name}</strong> ({sp.tier}) {sp.tagline ? `· ${sp.tagline}` : ''}</span>
              <button type="button" onClick={() => deleteSponsorMutation.mutate(sp.id)} className="text-rose-600"><Trash2 className="h-4 w-4" /></button>
            </div>
          ))}
        </div>
      </section>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <BarChart2 className="h-4 w-4 text-indigo-600" /> Live Audience Polls
        </h2>
        <form onSubmit={addPollMutation.mutate} className="space-y-3">
          <input required value={pollQuestion} onChange={(e) => setPollQuestion(e.target.value)} placeholder="Ask your attendees a live poll question..." className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <textarea required rows={3} value={pollOptionsText} onChange={(e) => setPollOptionsText(e.target.value)} placeholder="One option per line..." className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button type="submit" disabled={addPollMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
            Launch Poll
          </button>
        </form>
        <div className="divide-y divide-slate-100 text-sm">
          {enterpriseQuery.data?.polls.map((poll) => (
            <div key={poll.id} className="flex items-center justify-between gap-2 py-2.5">
              <div>
                <p className="font-semibold text-slate-900">{poll.question}</p>
                <p className="text-xs text-slate-500">{poll.totalVotes} votes · {poll.active ? 'OPEN' : 'CLOSED'}</p>
              </div>
              <div className="flex items-center gap-2">
                <button type="button" onClick={() => togglePollMutation.mutate(poll.id)} className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold">
                  {poll.active ? 'Close' : 'Reopen'}
                </button>
                <button type="button" onClick={() => deletePollMutation.mutate(poll.id)} className="text-rose-600"><Trash2 className="h-4 w-4" /></button>
              </div>
            </div>
          ))}
        </div>
      </section>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <FileDown className="h-4 w-4 text-indigo-600" /> Event Materials &amp; Speaker Decks
        </h2>
        <form onSubmit={addResourceMutation.mutate} className="grid gap-3 sm:grid-cols-3">
          <input required value={resTitle} onChange={(e) => setResTitle(e.target.value)} placeholder="Material title (e.g. Opening Keynote PDF)" className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <select value={resType} onChange={(e) => setResType(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm">
            <option value="SLIDES">Speaker Slides</option>
            <option value="FLOORMAP">Venue Floor Map</option>
            <option value="GUIDE">Attendee Welcome Guide</option>
            <option value="DATASET">Workshop Repo / Dataset</option>
          </select>
          <input required type="url" value={resUrl} onChange={(e) => setResUrl(e.target.value)} placeholder="https://..." className="rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input value={resDesc} onChange={(e) => setResDesc(e.target.value)} placeholder="Short description" className="rounded-lg border border-slate-300 px-3 py-2 text-sm sm:col-span-2" />
          <label className="flex items-center gap-2 text-xs font-semibold text-slate-700">
            <input type="checkbox" checked={resAttendeeOnly} onChange={(e) => setResAttendeeOnly(e.target.checked)} className="h-4 w-4 rounded" />
            Restrict to ticket holders only
          </label>
          <button type="submit" disabled={addResourceMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 sm:w-fit">
            Publish Material
          </button>
        </form>
        <div className="divide-y divide-slate-100 text-sm">
          {enterpriseQuery.data?.resources.map((r) => (
            <div key={r.id} className="flex items-center justify-between py-2.5">
              <span><strong>{r.title}</strong> ({r.resourceType}) · {r.attendeeOnly ? 'Ticket-Holders Only' : 'Public'}</span>
              <button type="button" onClick={() => deleteResourceMutation.mutate(r.id)} className="text-rose-600"><Trash2 className="h-4 w-4" /></button>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
