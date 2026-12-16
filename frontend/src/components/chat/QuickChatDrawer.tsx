import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, CheckCheck, ExternalLink, MessageSquare, Send, X } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import { subscribeStompTopic } from '../../lib/stompClient';
import { useAuth } from '../../context/AuthContext';
import { messagesHomeForRole } from '../auth/RouteGuards';
import type { ApiResponse, ChatConversation, ChatMessage, PagedResponse } from '../../types/api';
import { LoadingState } from '../ui/Feedback';

export interface QuickChatTarget {
  organizerId?: string;
  targetUserId?: string;
  recipientName: string;
  recipientRoleLabel?: string;
  eventId?: string;
  subject?: string;
}

export function QuickChatDrawer({
  target,
  onClose,
}: {
  target: QuickChatTarget | null;
  onClose: () => void;
}) {
  const { user, isAuthenticated } = useAuth();
  const queryClient = useQueryClient();
  const [conversation, setConversation] = useState<ChatConversation | null>(null);
  const [initError, setInitError] = useState<string | null>(null);
  const [draft, setDraft] = useState('');
  const bottomRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (!target || !isAuthenticated) {
      setConversation(null);
      setInitError(null);
      return;
    }

    let cancelled = false;
    setInitError(null);
    apiClient
      .post<ApiResponse<ChatConversation>>('/chat/conversations/start', {
        organizerId: target.organizerId ?? null,
        targetUserId: target.targetUserId ?? null,
        eventId: target.eventId ?? null,
        subject: target.subject ?? null,
      })
      .then((res) => {
        if (!cancelled) {
          setConversation(res.data.data);
          void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
        }
      })
      .catch((err) => {
        if (!cancelled) setInitError(getApiErrorMessage(err));
      });

    return () => {
      cancelled = true;
    };
  }, [target, isAuthenticated, queryClient]);

  const messagesQuery = useQuery({
    queryKey: ['chat', 'messages', conversation?.id],
    enabled: Boolean(conversation?.id) && Boolean(target),
    refetchInterval: 4000,
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<ChatMessage>>>(
        `/chat/conversations/${conversation!.id}/messages?size=100`
      );
      void queryClient.invalidateQueries({ queryKey: ['chat', 'unread-count'] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
      return res.data.data;
    },
  });

  useEffect(() => {
    if (!conversation?.id) return;
    return subscribeStompTopic(`/topic/chat/conversations/${conversation.id}`, () => {
      void queryClient.invalidateQueries({ queryKey: ['chat', 'messages', conversation.id] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'unread-count'] });
    });
  }, [conversation?.id, queryClient]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView?.({ behavior: 'smooth' });
  }, [messagesQuery.data?.content.length]);

  const sendMutation = useMutation({
    mutationFn: async (text: string) => {
      const res = await apiClient.post<ApiResponse<ChatMessage>>(
        `/chat/conversations/${conversation!.id}/messages`,
        { content: text }
      );
      return res.data.data;
    },
    onSuccess: () => {
      setDraft('');
      void queryClient.invalidateQueries({ queryKey: ['chat', 'messages', conversation?.id] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
    },
    onError: (err) => setInitError(getApiErrorMessage(err)),
  });

  if (!target) return null;

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const text = draft.trim();
    if (!text || !conversation?.id || sendMutation.isPending) return;
    sendMutation.mutate(text);
  };

  return (
    <div
      className="fixed inset-0 z-50 flex justify-end bg-slate-900/50 backdrop-blur-[1px]"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="flex h-full w-full max-w-md flex-col bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <MessageSquare className="h-4 w-4 shrink-0 text-indigo-600" />
              <h2 className="truncate text-sm font-bold text-slate-900">{target.recipientName}</h2>
              {target.recipientRoleLabel && (
                <span className="rounded-full bg-indigo-50 px-2 py-0.5 text-[10px] font-semibold text-indigo-700">
                  {target.recipientRoleLabel}
                </span>
              )}
            </div>
            {(conversation?.eventTitle || target.subject) && (
              <p className="mt-0.5 truncate text-xs text-slate-500">
                Re: {conversation?.eventTitle || target.subject}
              </p>
            )}
          </div>
          <div className="flex items-center gap-1">
            {user && conversation && (
              <Link
                to={`${messagesHomeForRole(user.role)}?conversationId=${conversation.id}`}
                onClick={onClose}
                title="Open full Messages inbox"
                className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-indigo-600"
              >
                <ExternalLink className="h-4 w-4" />
              </Link>
            )}
            <button
              type="button"
              onClick={onClose}
              aria-label="Close chat"
              className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
        </div>

        <div className="flex-1 space-y-3 overflow-y-auto bg-slate-50 p-4">
          {initError && (
            <p className="rounded-lg border border-rose-200 bg-rose-50 p-2.5 text-xs text-rose-700">
              {initError}
            </p>
          )}
          {!conversation && !initError ? (
            <LoadingState label="Opening chat..." />
          ) : messagesQuery.isLoading ? (
            <LoadingState label="Loading messages..." />
          ) : (messagesQuery.data?.content.length ?? 0) === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-300 bg-white p-6 text-center text-xs text-slate-500">
              No messages yet. Say hello to start chatting with {target.recipientName}!
            </div>
          ) : (
            messagesQuery.data?.content.map((m) => (
              <div
                key={m.id}
                className={`flex flex-col ${m.sentByMe ? 'items-end' : 'items-start'}`}
              >
                <div
                  className={`max-w-[85%] rounded-2xl px-3.5 py-2.5 text-sm shadow-2xs ${
                    m.sentByMe
                      ? 'rounded-br-sm bg-indigo-600 text-white'
                      : 'rounded-bl-sm border border-slate-200 bg-white text-slate-800'
                  }`}
                >
                  <p className="whitespace-pre-wrap break-words">{m.content}</p>
                </div>
                <div className="mt-1 flex items-center gap-1 text-[10px] text-slate-400">
                  <span>{formatEventDate(m.createdAt)}</span>
                  {m.sentByMe &&
                    (m.read ? (
                      <CheckCheck className="h-3 w-3 text-indigo-500" />
                    ) : (
                      <Check className="h-3 w-3 text-slate-400" />
                    ))}
                </div>
              </div>
            ))
          )}
          <div ref={bottomRef} />
        </div>

        <form onSubmit={handleSubmit} className="border-t border-slate-200 bg-white p-3">
          <div className="flex items-end gap-2">
            <textarea
              rows={2}
              maxLength={4000}
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter' && !e.shiftKey) {
                  e.preventDefault();
                  handleSubmit(e);
                }
              }}
              placeholder="Write a message... (Enter to send)"
              className="flex-1 resize-none rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
            <button
              type="submit"
              disabled={!conversation || sendMutation.isPending || !draft.trim()}
              className="inline-flex h-10 items-center justify-center gap-1.5 rounded-xl bg-indigo-600 px-4 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              <Send className="h-4 w-4" />
              <span>Send</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
