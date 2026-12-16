import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  Award,
  BarChart2,
  CheckCircle2,
  ExternalLink,
  FileDown,
  Lock,
  MessageCircle,
  Trash2,
  Users,
} from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { useAuth } from '../../context/AuthContext';
import type { ApiResponse, EventEnterpriseDetail, EventPoll } from '../../types/api';
import type { QuickChatTarget } from '../chat/QuickChatDrawer';

export function EventEnterpriseSections({
  eventId,
  eventTitle,
  enterprise,
  onStartChat,
}: {
  eventId: string;
  eventTitle: string;
  enterprise: EventEnterpriseDetail;
  onStartChat: (target: QuickChatTarget) => void;
}) {
  const { user, isAuthenticated } = useAuth();
  const queryClient = useQueryClient();
  const [netOpen, setNetOpen] = useState(false);
  const [headline, setHeadline] = useState('');
  const [company, setCompany] = useState('');
  const [linkedinUrl, setLinkedinUrl] = useState('');
  const [interests, setInterests] = useState('');
  const [lookingFor, setLookingFor] = useState('Networking & Collaboration');
  const [actionMsg, setActionMsg] = useState<string | null>(null);

  const voteMutation = useMutation({
    mutationFn: async ({ pollId, optionId }: { pollId: string; optionId: string }) => {
      setActionMsg(null);
      return (
        await apiClient.post<ApiResponse<EventPoll>>(`/events/${eventId}/polls/${pollId}/vote`, { optionId })
      ).data.data;
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] });
    },
    onError: (err) => setActionMsg(getApiErrorMessage(err)),
  });

  const joinNetworkingMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setActionMsg(null);
      await apiClient.post(`/events/${eventId}/networking`, {
        headline,
        company: company || null,
        linkedinUrl: linkedinUrl || null,
        interests: interests || null,
        lookingFor: lookingFor || null,
      });
    },
    onSuccess: () => {
      setNetOpen(false);
      setActionMsg('Your networking profile is now visible to event attendees.');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] });
    },
    onError: (err) => setActionMsg(getApiErrorMessage(err)),
  });

  const leaveNetworkingMutation = useMutation({
    mutationFn: async () => {
      await apiClient.delete(`/events/${eventId}/networking/me`);
    },
    onSuccess: () => {
      setActionMsg('Removed your networking card from this event.');
      void queryClient.invalidateQueries({ queryKey: ['events', eventId, 'enterprise'] });
    },
  });

  const myProfile = enterprise.networkingProfiles.find((p) => p.userId === user?.id);

  return (
    <div className="space-y-8">
      {actionMsg && (
        <div className="rounded-xl border border-indigo-200 bg-indigo-50 p-3 text-xs font-medium text-indigo-800">
          {actionMsg}
        </div>
      )}

      {enterprise.sponsors.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
            <Award className="h-5 w-5 text-amber-500" /> Sponsors &amp; Global Partners
          </h2>
          <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {enterprise.sponsors.map((sp) => (
              <div key={sp.id} className="flex flex-col justify-between rounded-xl border border-slate-200 bg-slate-50/70 p-4">
                <div>
                  <div className="flex items-center justify-between gap-2">
                    <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider text-amber-900">
                      {sp.tier}
                    </span>
                    {sp.websiteUrl && (
                      <a
                        href={sp.websiteUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="text-xs font-semibold text-indigo-600 hover:underline"
                      >
                        <ExternalLink className="h-3.5 w-3.5" />
                      </a>
                    )}
                  </div>
                  <div className="mt-3 flex items-center gap-3">
                    {sp.logoUrl && (
                      <img src={sp.logoUrl} alt={sp.name} className="h-10 w-10 rounded-lg border border-slate-200 bg-white object-contain p-1" />
                    )}
                    <p className="font-bold text-slate-900">{sp.name}</p>
                  </div>
                  {sp.tagline && <p className="mt-2 text-xs text-slate-600">{sp.tagline}</p>}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {enterprise.polls.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
            <BarChart2 className="h-5 w-5 text-indigo-600" /> Live Audience Polls
          </h2>
          <div className="mt-4 space-y-5">
            {enterprise.polls.map((poll) => (
              <div key={poll.id} className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
                <div className="flex items-center justify-between gap-2">
                  <p className="font-bold text-slate-900">{poll.question}</p>
                  <span className="text-xs font-semibold text-slate-500">
                    {poll.totalVotes} vote(s) {!poll.active && '· Closed'}
                  </span>
                </div>

                <div className="mt-3 space-y-2">
                  {poll.options.map((opt) => {
                    const selected = poll.myVotedOptionId === opt.id;
                    return (
                      <button
                        key={opt.id}
                        type="button"
                        disabled={!poll.active || !isAuthenticated || voteMutation.isPending}
                        onClick={() => voteMutation.mutate({ pollId: poll.id, optionId: opt.id })}
                        className={`relative w-full overflow-hidden rounded-lg border px-3.5 py-2.5 text-left text-xs transition ${
                          selected
                            ? 'border-indigo-400 bg-indigo-50/70 font-semibold text-indigo-900'
                            : 'border-slate-200 bg-white text-slate-800 hover:border-indigo-300'
                        }`}
                      >
                        <div
                          className="absolute inset-y-0 left-0 bg-indigo-100/70 transition-all"
                          style={{ width: `${opt.percentage}%` }}
                        />
                        <div className="relative flex items-center justify-between gap-2">
                          <span className="flex items-center gap-1.5">
                            {selected && <CheckCircle2 className="h-3.5 w-3.5 text-indigo-600" />}
                            {opt.label}
                          </span>
                          <span className="font-semibold text-slate-600">
                            {opt.percentage}% ({opt.votesCount})
                          </span>
                        </div>
                      </button>
                    );
                  })}
                </div>
                {!isAuthenticated && poll.active && (
                  <p className="mt-2 text-xs text-slate-500">
                    <Link to="/login" className="font-semibold text-indigo-600 hover:underline">Sign in</Link> to vote on live polls.
                  </p>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {enterprise.resources.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
            <FileDown className="h-5 w-5 text-indigo-600" /> Event Materials &amp; Speaker Decks
          </h2>
          <div className="mt-4 divide-y divide-slate-100">
            {enterprise.resources.map((res) => (
              <div key={res.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="rounded bg-slate-100 px-2 py-0.5 text-[10px] font-bold uppercase text-slate-600">
                      {res.resourceType}
                    </span>
                    <p className="text-sm font-bold text-slate-900">{res.title}</p>
                    {res.attendeeOnly && (
                      <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2 py-0.5 text-[10px] font-semibold text-amber-800">
                        <Lock className="h-2.5 w-2.5" /> Ticket Holders Only
                      </span>
                    )}
                  </div>
                  {res.description && <p className="mt-0.5 text-xs text-slate-600">{res.description}</p>}
                </div>
                {res.accessible && res.resourceUrl ? (
                  <a
                    href={res.resourceUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                  >
                    <FileDown className="h-3.5 w-3.5" /> Open Material
                  </a>
                ) : (
                  <span className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-500">
                    <Lock className="h-3.5 w-3.5" /> Book Ticket to Unlock
                  </span>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
              <Users className="h-5 w-5 text-indigo-600" /> Attendee Networking Directory ({enterprise.networkingProfiles.length})
            </h2>
            <p className="text-xs text-slate-500">
              Introduce yourself to other attendees joining {eventTitle} and connect directly.
            </p>
          </div>
          {isAuthenticated ? (
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => {
                  if (myProfile) {
                    setHeadline(myProfile.headline);
                    setCompany(myProfile.company || '');
                    setLinkedinUrl(myProfile.linkedinUrl || '');
                    setInterests(myProfile.interests || '');
                    setLookingFor(myProfile.lookingFor || 'Networking & Collaboration');
                  }
                  setNetOpen((v) => !v);
                }}
                className="rounded-xl bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
              >
                {myProfile ? 'Edit My Card' : 'Join Networking'}
              </button>
              {myProfile && (
                <button
                  type="button"
                  onClick={() => leaveNetworkingMutation.mutate()}
                  className="inline-flex items-center gap-1 rounded-xl border border-rose-200 px-3 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                >
                  <Trash2 className="h-3.5 w-3.5" /> Opt Out
                </button>
              )}
            </div>
          ) : (
            <Link to="/login" className="rounded-xl border border-indigo-200 px-3.5 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-50">
              Sign In to Network
            </Link>
          )}
        </div>

        {netOpen && (
          <form onSubmit={joinNetworkingMutation.mutate} className="mt-4 grid gap-3 rounded-xl border border-indigo-100 bg-indigo-50/40 p-4 sm:grid-cols-2">
            <input
              required
              value={headline}
              onChange={(e) => setHeadline(e.target.value)}
              placeholder="Headline (e.g. Senior FinTech Engineer)"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs"
            />
            <input
              value={company}
              onChange={(e) => setCompany(e.target.value)}
              placeholder="Company / Organization"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs"
            />
            <input
              value={interests}
              onChange={(e) => setInterests(e.target.value)}
              placeholder="Interests (e.g. AI, SaaS, Investing)"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs"
            />
            <input
              value={lookingFor}
              onChange={(e) => setLookingFor(e.target.value)}
              placeholder="Looking for (Co-founders, Hiring, Clients...)"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs"
            />
            <input
              type="url"
              value={linkedinUrl}
              onChange={(e) => setLinkedinUrl(e.target.value)}
              placeholder="LinkedIn or Website URL (optional)"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs sm:col-span-2"
            />
            <div className="flex gap-2 sm:col-span-2">
              <button type="submit" disabled={joinNetworkingMutation.isPending} className="rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white">
                Save Networking Card
              </button>
              <button type="button" onClick={() => setNetOpen(false)} className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700">
                Cancel
              </button>
            </div>
          </form>
        )}

        {enterprise.networkingProfiles.length > 0 && (
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            {enterprise.networkingProfiles.map((p) => (
              <div key={p.id} className="rounded-xl border border-slate-200 bg-slate-50/70 p-4 text-xs">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="text-sm font-bold text-slate-900">{p.fullName}</p>
                    <p className="font-medium text-indigo-700">{p.headline}{p.company ? ` @ ${p.company}` : ''}</p>
                  </div>
                  <div className="flex items-center gap-1.5">
                    {p.linkedinUrl && (
                      <a href={p.linkedinUrl} target="_blank" rel="noreferrer" className="rounded-lg border border-slate-200 bg-white p-1.5 text-slate-600 hover:text-indigo-600">
                        <ExternalLink className="h-3.5 w-3.5" />
                      </a>
                    )}
                    {isAuthenticated && user?.id !== p.userId && p.role === 'ORGANIZER' && (
                      <button
                        type="button"
                        onClick={() =>
                          onStartChat({
                            organizerId: p.userId,
                            recipientName: p.fullName,
                            recipientRoleLabel: 'Organizer',
                            eventId,
                            subject: eventTitle,
                          })
                        }
                        className="rounded-lg border border-indigo-200 bg-white p-1.5 text-indigo-600 hover:bg-indigo-50"
                      >
                        <MessageCircle className="h-3.5 w-3.5" />
                      </button>
                    )}
                  </div>
                </div>
                {p.lookingFor && <p className="mt-2 text-slate-600">Looking for: <strong>{p.lookingFor}</strong></p>}
                {p.interests && <p className="mt-0.5 text-slate-500">Interests: {p.interests}</p>}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
