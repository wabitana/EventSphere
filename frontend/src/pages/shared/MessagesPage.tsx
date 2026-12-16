import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Check,
  CheckCheck,
  MessageSquare,
  Plus,
  Search,
  Send,
  UserCircle2,
  X,
} from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import { subscribeStompTopic } from '../../lib/stompClient';
import { useAuth } from '../../context/AuthContext';
import type {
  ApiResponse,
  ChatContact,
  ChatConversation,
  ChatMessage,
  PagedResponse,
} from '../../types/api';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/Feedback';

export function MessagesPage() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();

  const [selectedId, setSelectedId] = useState<string>(searchParams.get('conversationId') || '');
  const [searchTerm, setSearchTerm] = useState('');
  const [draft, setDraft] = useState('');
  const [pickerOpen, setPickerOpen] = useState(false);
  const [contactSearch, setContactSearch] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement | null>(null);

  const conversationsQuery = useQuery({
    queryKey: ['chat', 'conversations'],
    refetchInterval: 6000,
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<ChatConversation>>>('/chat/conversations?size=100')).data.data.content,
  });

  const contactsQuery = useQuery({
    queryKey: ['chat', 'contacts'],
    enabled: pickerOpen,
    queryFn: async () => (await apiClient.get<ApiResponse<ChatContact[]>>('/chat/contacts')).data.data,
  });

  useEffect(() => {
    const paramId = searchParams.get('conversationId');
    if (paramId) {
      setSelectedId(paramId);
    } else if (!selectedId && conversationsQuery.data && conversationsQuery.data.length > 0) {
      setSelectedId(conversationsQuery.data[0].id);
    }
  }, [searchParams, conversationsQuery.data, selectedId]);

  useEffect(() => {
    if (!user?.id) return;
    return subscribeStompTopic(`/topic/chat/user/${user.id}`, () => {
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'unread-count'] });
    });
  }, [user?.id, queryClient]);

  useEffect(() => {
    if (!selectedId) return;
    return subscribeStompTopic(`/topic/chat/conversations/${selectedId}`, () => {
      void queryClient.invalidateQueries({ queryKey: ['chat', 'messages', selectedId] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'unread-count'] });
    });
  }, [selectedId, queryClient]);

  const activeConversation = useMemo(
    () => (conversationsQuery.data ?? []).find((c) => c.id === selectedId) ?? null,
    [conversationsQuery.data, selectedId]
  );

  const messagesQuery = useQuery({
    queryKey: ['chat', 'messages', selectedId],
    enabled: Boolean(selectedId),
    refetchInterval: 4000,
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<ChatMessage>>>(
        `/chat/conversations/${selectedId}/messages?size=100`
      );
      void queryClient.invalidateQueries({ queryKey: ['chat', 'unread-count'] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
      return res.data.data.content;
    },
  });

  useEffect(() => {
    bottomRef.current?.scrollIntoView?.({ behavior: 'smooth' });
  }, [messagesQuery.data?.length, selectedId]);

  const startConversationMutation = useMutation({
    mutationFn: async (contact: ChatContact) => {
      setErrorMsg(null);
      const isTargetOrganizer = contact.role === 'ORGANIZER';
      const res = await apiClient.post<ApiResponse<ChatConversation>>('/chat/conversations/start', {
        organizerId: isTargetOrganizer ? contact.userId : null,
        targetUserId: isTargetOrganizer ? null : contact.userId,
        eventId: contact.suggestedEventId ?? null,
      });
      return res.data.data;
    },
    onSuccess: (conv) => {
      setPickerOpen(false);
      setContactSearch('');
      setSelectedId(conv.id);
      setSearchParams({ conversationId: conv.id });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
    },
    onError: (err) => setErrorMsg(getApiErrorMessage(err)),
  });

  const sendMutation = useMutation({
    mutationFn: async (content: string) => {
      setErrorMsg(null);
      await apiClient.post(`/chat/conversations/${selectedId}/messages`, { content });
    },
    onSuccess: () => {
      setDraft('');
      void queryClient.invalidateQueries({ queryKey: ['chat', 'messages', selectedId] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
    },
    onError: (err) => setErrorMsg(getApiErrorMessage(err)),
  });

  const filteredConversations = (conversationsQuery.data ?? []).filter((c) => {
    const q = searchTerm.trim().toLowerCase();
    if (!q) return true;
    return (
      c.otherPartyName.toLowerCase().includes(q) ||
      (c.eventTitle ?? '').toLowerCase().includes(q) ||
      (c.subject ?? '').toLowerCase().includes(q) ||
      (c.lastMessagePreview ?? '').toLowerCase().includes(q)
    );
  });

  const filteredContacts = (contactsQuery.data ?? []).filter((c) => {
    const q = contactSearch.trim().toLowerCase();
    if (!q) return true;
    return (
      c.fullName.toLowerCase().includes(q) ||
      (c.organizationName ?? '').toLowerCase().includes(q) ||
      (c.contextLabel ?? '').toLowerCase().includes(q)
    );
  });

  const handleSend = (e: FormEvent) => {
    e.preventDefault();
    const text = draft.trim();
    if (!text || !selectedId || sendMutation.isPending) return;
    sendMutation.mutate(text);
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold text-slate-900">
            <MessageSquare className="h-6 w-6 text-indigo-600" /> Messages &amp; Direct Chat
          </h1>
          <p className="text-sm text-slate-600">
            Talk in real time between event organizers, attendees, assigned event staff, and platform support.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setPickerOpen(true)}
          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
        >
          <Plus className="h-4 w-4" /> New Chat
        </button>
      </div>

      {errorMsg && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">
          {errorMsg}
        </div>
      )}

      <div className="grid h-[70vh] min-h-[520px] overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-xs lg:grid-cols-12">
        <div className="flex flex-col border-b border-slate-200 lg:col-span-4 lg:border-b-0 lg:border-r">
          <div className="border-b border-slate-100 p-3">
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                placeholder="Search conversations..."
                className="w-full rounded-xl border border-slate-200 bg-slate-50 py-2 pl-9 pr-3 text-sm focus:border-indigo-500 focus:bg-white focus:outline-none"
              />
            </div>
          </div>

          <div className="flex-1 divide-y divide-slate-100 overflow-y-auto">
            {conversationsQuery.isLoading ? (
              <LoadingState label="Loading chats..." />
            ) : conversationsQuery.isError ? (
              <ErrorState message={getApiErrorMessage(conversationsQuery.error)} />
            ) : filteredConversations.length === 0 ? (
              <div className="p-6 text-center text-xs text-slate-500">
                No conversations yet. Click <strong>New Chat</strong> to start talking!
              </div>
            ) : (
              filteredConversations.map((c) => {
                const active = c.id === selectedId;
                return (
                  <button
                    key={c.id}
                    type="button"
                    onClick={() => {
                      setSelectedId(c.id);
                      setSearchParams({ conversationId: c.id });
                    }}
                    className={`flex w-full items-start justify-between gap-2 p-4 text-left transition ${
                      active ? 'bg-indigo-50/80' : 'hover:bg-slate-50'
                    }`}
                  >
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center gap-2">
                        <span className="truncate text-sm font-bold text-slate-900">
                          {c.otherPartyName}
                        </span>
                        <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold text-slate-600">
                          {c.otherPartyRole.replace('_', ' ')}
                        </span>
                      </div>
                      {(c.eventTitle || c.subject) && (
                        <p className="mt-0.5 truncate text-[11px] font-medium text-indigo-600">
                          {c.eventTitle || c.subject}
                        </p>
                      )}
                      <p className="mt-1 truncate text-xs text-slate-500">
                        {c.lastMessagePreview || 'Conversation started'}
                      </p>
                    </div>
                    <div className="flex shrink-0 flex-col items-end gap-1">
                      <span className="text-[10px] text-slate-400">
                        {formatEventDate(c.lastMessageAt)}
                      </span>
                      {c.unreadCount > 0 && (
                        <span className="inline-flex min-w-5 items-center justify-center rounded-full bg-indigo-600 px-1.5 py-0.5 text-[10px] font-bold text-white">
                          {c.unreadCount}
                        </span>
                      )}
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </div>

        <div className="flex flex-col lg:col-span-8">
          {!activeConversation ? (
            <div className="flex flex-1 items-center justify-center p-8">
              <EmptyState
                title="Select a conversation"
                description="Choose a conversation on the left or click New Chat to talk directly with an organizer or attendee."
              />
            </div>
          ) : (
            <>
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 px-5 py-3.5">
                <div className="flex items-center gap-3">
                  <UserCircle2 className="h-9 w-9 text-indigo-600" />
                  <div>
                    <div className="flex items-center gap-2">
                      <h2 className="text-base font-bold text-slate-900">
                        {activeConversation.otherPartyName}
                      </h2>
                      <span className="rounded-full bg-indigo-50 px-2 py-0.5 text-[10px] font-semibold text-indigo-700">
                        {activeConversation.otherPartyRole.replace('_', ' ')}
                      </span>
                    </div>
                    {activeConversation.eventId ? (
                      <Link
                        to={`/events/${activeConversation.eventId}`}
                        className="text-xs font-medium text-indigo-600 hover:underline"
                      >
                        Event: {activeConversation.eventTitle} &rarr;
                      </Link>
                    ) : activeConversation.subject ? (
                      <p className="text-xs text-slate-500">{activeConversation.subject}</p>
                    ) : null}
                  </div>
                </div>
              </div>

              <div className="flex-1 space-y-3 overflow-y-auto bg-slate-50 p-5">
                {messagesQuery.isLoading ? (
                  <LoadingState label="Loading messages..." />
                ) : messagesQuery.isError ? (
                  <ErrorState message={getApiErrorMessage(messagesQuery.error)} />
                ) : (messagesQuery.data?.length ?? 0) === 0 ? (
                  <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
                    No messages sent yet. Type below to say hello to {activeConversation.otherPartyName}.
                  </div>
                ) : (
                  messagesQuery.data?.map((m) => (
                    <div
                      key={m.id}
                      className={`flex flex-col ${m.sentByMe ? 'items-end' : 'items-start'}`}
                    >
                      <div
                        className={`max-w-[78%] rounded-2xl px-4 py-2.5 text-sm shadow-2xs ${
                          m.sentByMe
                            ? 'rounded-br-sm bg-indigo-600 text-white'
                            : 'rounded-bl-sm border border-slate-200 bg-white text-slate-800'
                        }`}
                      >
                        {!m.sentByMe && (
                          <p className="mb-0.5 text-[11px] font-semibold text-indigo-600">
                            {m.senderName}
                          </p>
                        )}
                        <p className="whitespace-pre-wrap break-words">{m.content}</p>
                      </div>
                      <div className="mt-1 flex items-center gap-1 text-[11px] text-slate-400">
                        <span>{formatEventDate(m.createdAt)}</span>
                        {m.sentByMe &&
                          (m.read ? (
                            <CheckCheck className="h-3.5 w-3.5 text-indigo-500" />
                          ) : (
                            <Check className="h-3.5 w-3.5 text-slate-400" />
                          ))}
                      </div>
                    </div>
                  ))
                )}
                <div ref={bottomRef} />
              </div>

              <form onSubmit={handleSend} className="border-t border-slate-200 bg-white p-3.5">
                <div className="flex items-end gap-2">
                  <textarea
                    rows={2}
                    maxLength={4000}
                    value={draft}
                    onChange={(e) => setDraft(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && !e.shiftKey) {
                        e.preventDefault();
                        handleSend(e);
                      }
                    }}
                    placeholder={`Message ${activeConversation.otherPartyName}... (Enter to send)`}
                    className="flex-1 resize-none rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                  <button
                    type="submit"
                    disabled={sendMutation.isPending || !draft.trim()}
                    className="inline-flex h-11 items-center justify-center gap-2 rounded-xl bg-indigo-600 px-5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
                  >
                    <Send className="h-4 w-4" /> Send
                  </button>
                </div>
              </form>
            </>
          )}
        </div>
      </div>

      {pickerOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4"
          onClick={(e) => {
            if (e.target === e.currentTarget) setPickerOpen(false);
          }}
        >
          <div className="w-full max-w-lg rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold text-slate-900">Start a New Chat</h2>
              <button
                type="button"
                onClick={() => setPickerOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <p className="mt-1 text-xs text-slate-500">
              {user?.role === 'ORGANIZER'
                ? 'Choose an attendee, event staff member, or platform administrator to message.'
                : 'Choose an event organizer to start talking directly.'}
            </p>

            <div className="relative mt-4">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={contactSearch}
                onChange={(e) => setContactSearch(e.target.value)}
                placeholder="Search by name, organization, or event..."
                className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm"
              />
            </div>

            <div className="mt-4 max-h-72 space-y-2 overflow-y-auto">
              {contactsQuery.isLoading ? (
                <LoadingState label="Loading contacts..." />
              ) : filteredContacts.length === 0 ? (
                <p className="py-6 text-center text-xs text-slate-500">No matching contacts available.</p>
              ) : (
                filteredContacts.map((contact) => (
                  <button
                    key={contact.userId}
                    type="button"
                    disabled={startConversationMutation.isPending}
                    onClick={() => startConversationMutation.mutate(contact)}
                    className="flex w-full items-center justify-between gap-3 rounded-xl border border-slate-200 p-3 text-left hover:border-indigo-300 hover:bg-indigo-50/40"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-sm font-bold text-slate-900">{contact.fullName}</p>
                      <p className="truncate text-xs text-slate-500">
                        {contact.organizationName || contact.contextLabel || contact.role}
                      </p>
                    </div>
                    <span className="shrink-0 rounded-lg bg-indigo-600 px-3 py-1 text-xs font-semibold text-white">
                      Chat
                    </span>
                  </button>
                ))
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
