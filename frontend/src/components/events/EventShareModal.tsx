import { useState } from 'react';
import { Check, Copy, Mail, Share2, X } from 'lucide-react';
import { apiClient } from '../../lib/apiClient';
import type { ApiResponse, EventEngagementSummary } from '../../types/api';

interface EventShareModalProps {
  eventId: string;
  eventTitle: string;
  onClose: () => void;
  onShared?: (updated: EventEngagementSummary) => void;
}

export function EventShareModal({ eventId, eventTitle, onClose, onShared }: EventShareModalProps) {
  const [copied, setCopied] = useState(false);
  const [recording, setRecording] = useState(false);
  const shareUrl = `${window.location.origin}/events/${eventId}`;

  const recordChannel = async (channel: string) => {
    try {
      setRecording(true);
      const res = await apiClient.post<ApiResponse<EventEngagementSummary>>(
        `/events/${eventId}/interactions/share`,
        { channel }
      );
      onShared?.(res.data.data);
    } catch {
      // keep share action non-blocking
    } finally {
      setRecording(false);
    }
  };

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(shareUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // clipboard blocked
    }
    await recordChannel('COPY_LINK');
  };

  const handleNativeShare = async () => {
    if (!navigator.share) return;
    try {
      await navigator.share({
        title: eventTitle,
        text: `Check out "${eventTitle}" on EventSphere!`,
        url: shareUrl,
      });
      await recordChannel('WEB_SHARE');
    } catch {
      // user cancelled share dialog
    }
  };

  const openSocial = (channel: string, url: string) => {
    void recordChannel(channel);
    window.open(url, '_blank', 'noopener,noreferrer');
  };

  const encodedUrl = encodeURIComponent(shareUrl);
  const encodedTitle = encodeURIComponent(`Check out ${eventTitle} on EventSphere!`);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
        <div className="flex items-start justify-between gap-3">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
              <Share2 className="h-5 w-5 text-indigo-600" /> Share Event
            </h2>
            <p className="mt-1 line-clamp-1 text-xs text-slate-500">{eventTitle}</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close share dialog"
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="mt-4 flex items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 p-2">
          <input
            type="text"
            readOnly
            value={shareUrl}
            aria-label="Event share link"
            className="w-full bg-transparent px-2 text-xs text-slate-700 focus:outline-none"
          />
          <button
            type="button"
            disabled={recording}
            onClick={() => void handleCopy()}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
          >
            {copied ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
            <span>{copied ? 'Copied!' : 'Copy Link'}</span>
          </button>
        </div>

        {typeof navigator !== 'undefined' && typeof navigator.share === 'function' && (
          <button
            type="button"
            onClick={() => void handleNativeShare()}
            className="mt-3 flex w-full items-center justify-center gap-2 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
          >
            <Share2 className="h-3.5 w-3.5" /> Share via Device Apps
          </button>
        )}

        <div className="mt-4 grid grid-cols-2 gap-2 text-xs font-semibold sm:grid-cols-3">
          <button
            type="button"
            onClick={() => openSocial('WHATSAPP', `https://wa.me/?text=${encodedTitle}%20${encodedUrl}`)}
            className="rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-emerald-800 hover:bg-emerald-100"
          >
            WhatsApp
          </button>
          <button
            type="button"
            onClick={() => openSocial('TELEGRAM', `https://t.me/share/url?url=${encodedUrl}&text=${encodedTitle}`)}
            className="rounded-xl border border-sky-200 bg-sky-50 px-3 py-2 text-sky-800 hover:bg-sky-100"
          >
            Telegram
          </button>
          <button
            type="button"
            onClick={() => openSocial('X', `https://twitter.com/intent/tweet?text=${encodedTitle}&url=${encodedUrl}`)}
            className="rounded-xl border border-slate-300 bg-slate-100 px-3 py-2 text-slate-900 hover:bg-slate-200"
          >
            X / Twitter
          </button>
          <button
            type="button"
            onClick={() => openSocial('LINKEDIN', `https://www.linkedin.com/sharing/share-offsite/?url=${encodedUrl}`)}
            className="rounded-xl border border-blue-200 bg-blue-50 px-3 py-2 text-blue-800 hover:bg-blue-100"
          >
            LinkedIn
          </button>
          <button
            type="button"
            onClick={() => openSocial('FACEBOOK', `https://www.facebook.com/sharer/sharer.php?u=${encodedUrl}`)}
            className="rounded-xl border border-indigo-200 bg-indigo-50 px-3 py-2 text-indigo-800 hover:bg-indigo-100"
          >
            Facebook
          </button>
          <button
            type="button"
            onClick={() => {
              void recordChannel('EMAIL');
              window.location.href = `mailto:?subject=${encodedTitle}&body=${encodedUrl}`;
            }}
            className="inline-flex items-center justify-center gap-1 rounded-xl border border-slate-200 bg-white px-3 py-2 text-slate-700 hover:bg-slate-50"
          >
            <Mail className="h-3.5 w-3.5" /> Email
          </button>
        </div>
      </div>
    </div>
  );
}
