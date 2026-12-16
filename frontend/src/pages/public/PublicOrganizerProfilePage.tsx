import { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Globe, Mail, MessageCircle, ShieldCheck, Star, UserCheck, UserPlus, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { useAuth } from '../../context/AuthContext';
import type { ApiResponse, PublicOrganizerProfile } from '../../types/api';
import { EventCard } from '../../components/events/EventCard';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/Feedback';
import { useBatchEventEngagements } from '../../hooks/useBatchEventEngagements';
import { QuickChatDrawer, type QuickChatTarget } from '../../components/chat/QuickChatDrawer';

export function PublicOrganizerProfilePage() {
  const { organizerId } = useParams<{ organizerId: string }>();
  const { user, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [chatTarget, setChatTarget] = useState<QuickChatTarget | null>(null);

  const query = useQuery({
    queryKey: ['public-organizer', organizerId],
    enabled: Boolean(organizerId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PublicOrganizerProfile>>(`/public/organizers/${organizerId}`)).data.data,
  });

  const { engagements, updateEngagement } = useBatchEventEngagements(query.data?.publishedEvents);

  const followMutation = useMutation({
    mutationFn: async (currentlyFollowing: boolean) => {
      if (currentlyFollowing) {
        await apiClient.delete(`/organizers/${organizerId}/follow`);
      } else {
        await apiClient.post(`/organizers/${organizerId}/follow`);
      }
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['public-organizer', organizerId] });
      void queryClient.invalidateQueries({ queryKey: ['follows', 'me'] });
    },
  });

  if (query.isLoading) return <LoadingState label="Loading organizer profile..." />;
  if (query.isError || !query.data) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <ErrorState message={getApiErrorMessage(query.error, 'Organizer profile not found')} />
      </div>
    );
  }

  const org = query.data;

  const handleFollowClick = () => {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: `/organizers/${organizerId}` } });
      return;
    }
    followMutation.mutate(org.following);
  };

  return (
    <div className="mx-auto max-w-7xl space-y-8 px-4 py-10 sm:px-6 lg:px-8">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs sm:p-8">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-2">
              <h1 className="text-2xl font-extrabold text-slate-900 sm:text-3xl">{org.organizationName}</h1>
              {org.verifiedOrganizer && (
                <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700 ring-1 ring-emerald-200">
                  <ShieldCheck className="h-3.5 w-3.5" /> Verified Organizer
                </span>
              )}
            </div>
            {org.bio && <p className="max-w-2xl text-sm text-slate-600">{org.bio}</p>}
            <div className="flex flex-wrap items-center gap-4 pt-2 text-xs text-slate-500">
              <span className="inline-flex items-center gap-1 font-semibold text-slate-700">
                <Users className="h-4 w-4 text-indigo-600" /> {org.followersCount} followers
              </span>
              <span className="inline-flex items-center gap-1 font-semibold text-amber-600">
                <Star className="h-4 w-4 fill-current" /> {org.averageRating > 0 ? `${org.averageRating}/5 rating` : 'No ratings yet'}
              </span>
              {org.websiteUrl && (
                <a href={org.websiteUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-indigo-600 hover:underline">
                  <Globe className="h-3.5 w-3.5" /> Website
                </a>
              )}
              {org.contactEmail && (
                <a href={`mailto:${org.contactEmail}`} className="inline-flex items-center gap-1 text-indigo-600 hover:underline">
                  <Mail className="h-3.5 w-3.5" /> {org.contactEmail}
                </a>
              )}
            </div>
          </div>

          <div className="flex flex-wrap gap-2">
            {user?.id !== org.organizerId && (
              <button
                type="button"
                onClick={() => {
                  if (!isAuthenticated) {
                    navigate('/login', { state: { from: `/organizers/${organizerId}` } });
                    return;
                  }
                  setChatTarget({
                    organizerId: org.organizerId,
                    recipientName: org.organizationName,
                    recipientRoleLabel: 'Organizer',
                    subject: org.organizationName,
                  });
                }}
                className="inline-flex items-center gap-2 rounded-xl border border-indigo-200 bg-white px-4 py-2.5 text-sm font-semibold text-indigo-700 hover:bg-indigo-50"
              >
                <MessageCircle className="h-4 w-4" /> Chat with Organizer
              </button>
            )}
            <button
              type="button"
              disabled={followMutation.isPending}
              onClick={handleFollowClick}
              className={`inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition ${
                org.following
                  ? 'border border-indigo-200 bg-indigo-50 text-indigo-700 hover:bg-indigo-100'
                  : 'bg-indigo-600 text-white hover:bg-indigo-700'
              }`}
            >
              {org.following ? <UserCheck className="h-4 w-4" /> : <UserPlus className="h-4 w-4" />}
              <span>{org.following ? 'Following' : 'Follow Organizer'}</span>
            </button>
          </div>
        </div>
      </div>

      <div>
        <h2 className="text-xl font-bold text-slate-900">Published Events ({org.publishedEvents.length})</h2>
        {org.publishedEvents.length === 0 ? (
          <div className="mt-4">
            <EmptyState title="No published events" description="Follow this organizer to be alerted when their next event launches." />
          </div>
        ) : (
          <div className="mt-5 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {org.publishedEvents.map((event) => (
              <EventCard
                key={event.id}
                event={event}
                engagement={engagements[event.id]}
                onEngagementChange={updateEngagement}
              />
            ))}
          </div>
        )}
      </div>

      <QuickChatDrawer target={chatTarget} onClose={() => setChatTarget(null)} />
    </div>
  );
}
