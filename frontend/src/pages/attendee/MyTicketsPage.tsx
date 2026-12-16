import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, Copy, Download, ExternalLink, Mail, Printer, QrCode, Search, Send, X } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, IssuedTicket, PagedResponse, TicketTransferResult } from '../../types/api';
import {
  EmptyState,
  ErrorState,
  LoadingState,
  PaginationControls,
  StatusBadge,
} from '../../components/ui/Feedback';

export function MyTicketsPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [selectedTicket, setSelectedTicket] = useState<IssuedTicket | null>(null);
  const [qrObjectUrl, setQrObjectUrl] = useState<string | null>(null);
  const [qrLoading, setQrLoading] = useState(false);
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [search, setSearch] = useState('');

  const [transferTarget, setTransferTarget] = useState<IssuedTicket | null>(null);
  const [recipientEmail, setRecipientEmail] = useState('');
  const [transferMsg, setTransferMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const query = useQuery({
    queryKey: ['tickets', 'me', page],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<IssuedTicket>>>(`/tickets/me?page=${page}&size=10`);
      return res.data.data;
    },
  });

  const transferMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      if (!transferTarget) return null;
      const res = await apiClient.post<ApiResponse<TicketTransferResult>>(
        `/tickets/${transferTarget.id}/transfer`,
        { recipientEmail }
      );
      return res.data.data;
    },
    onSuccess: (data) => {
      if (data) {
        setTransferMsg({
          ok: true,
          text: `Ticket ${data.previousSerial} transferred to ${data.recipientEmail}. New serial: ${data.newSerial}.`,
        });
      }
      setRecipientEmail('');
      setTransferTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['tickets', 'me'] });
    },
    onError: (err) => {
      setTransferMsg({ ok: false, text: getApiErrorMessage(err) });
    },
  });

  const resendPassMutation = useMutation({
    mutationFn: async (ticketId: string) => {
      await apiClient.post(`/tickets/${ticketId}/resend-email`);
    },
    onSuccess: () => {
      setTransferMsg({ ok: true, text: 'Digital ticket pass sent to your email address.' });
    },
    onError: (err) => {
      setTransferMsg({ ok: false, text: getApiErrorMessage(err) });
    },
  });

  useEffect(() => {
    let active = true;
    let currentUrl: string | null = null;

    if (!selectedTicket) {
      setQrObjectUrl(null);
      return;
    }

    setQrLoading(true);
    apiClient
      .get<Blob>(`/tickets/${selectedTicket.id}/qr`, { responseType: 'blob' })
      .then((res) => {
        if (!active) return;
        currentUrl = URL.createObjectURL(res.data);
        setQrObjectUrl(currentUrl);
      })
      .finally(() => {
        if (active) setQrLoading(false);
      });

    return () => {
      active = false;
      if (currentUrl) URL.revokeObjectURL(currentUrl);
    };
  }, [selectedTicket]);

  const copyPayload = async (ticket: IssuedTicket) => {
    try {
      await navigator.clipboard.writeText(ticket.qrPayload);
      setCopiedId(ticket.id);
      setTimeout(() => setCopiedId((prev) => (prev === ticket.id ? null : prev)), 2000);
    } catch {
      // clipboard blocked in non-HTTPS contexts
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">My Digital Tickets</h1>
          <p className="text-sm text-slate-600">
            Present your QR pass for organizer gate scanning, email/download/print it, or transfer unused tickets securely.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search event or serial..."
              className="rounded-xl border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="ALL">All Statuses</option>
            <option value="VALID">Valid</option>
            <option value="USED">Checked In (Used)</option>
            <option value="CANCELLED">Cancelled</option>
            <option value="REFUNDED">Refunded</option>
          </select>
        </div>
      </div>

      {transferMsg && (
        <div
          className={`rounded-xl border p-3.5 text-sm ${
            transferMsg.ok
              ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
              : 'border-rose-200 bg-rose-50 text-rose-700'
          }`}
        >
          {transferMsg.text}
        </div>
      )}

      {query.isLoading ? (
        <LoadingState label="Loading your tickets..." />
      ) : query.isError ? (
        <ErrorState message={getApiErrorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : !query.data || query.data.content.length === 0 ? (
        <EmptyState
          title="No issued tickets yet"
          description="Tickets are generated automatically once your booking is confirmed."
        />
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-2">
            {query.data.content
              .filter((t) => {
                if (statusFilter !== 'ALL' && t.status !== statusFilter) return false;
                const q = search.trim().toLowerCase();
                if (!q) return true;
                return (
                  t.eventTitle.toLowerCase().includes(q) ||
                  t.ticketSerial.toLowerCase().includes(q) ||
                  t.ticketTypeName.toLowerCase().includes(q)
                );
              })
              .map((t) => (
              <div key={t.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="font-mono text-xs font-semibold text-indigo-600">{t.ticketSerial}</p>
                    <h3 className="mt-1 text-base font-bold text-slate-900">{t.eventTitle}</h3>
                    <p className="text-xs text-slate-500">
                      {t.ticketTypeName} &middot; {t.venueName}, {t.venueCity}
                    </p>
                  </div>
                  <StatusBadge status={t.status} />
                </div>

                <p className="mt-3 text-xs text-slate-600">
                  {formatEventDate(t.eventStartAt, t.eventTimezone)} ({t.eventTimezone})
                </p>

                <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3">
                  <span className="text-xs text-slate-500">Booking {t.bookingReference}</span>
                  <div className="flex flex-wrap gap-2">
                    <Link
                      to={`/events/${t.eventId}`}
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <ExternalLink className="h-3.5 w-3.5" /> Event Page
                    </Link>
                    <button
                      type="button"
                      disabled={resendPassMutation.isPending}
                      onClick={() => resendPassMutation.mutate(t.id)}
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <Mail className="h-3.5 w-3.5" /> Email Pass
                    </button>
                    {t.status === 'VALID' && (
                      <button
                        type="button"
                        onClick={() => {
                          setTransferMsg(null);
                          setTransferTarget(t);
                        }}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <Send className="h-3.5 w-3.5" /> Transfer
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => setSelectedTicket(t)}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                    >
                      <QrCode className="h-3.5 w-3.5" /> View QR Pass
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
          <PaginationControls page={query.data.page} totalPages={query.data.totalPages} onPageChange={setPage} />
        </>
      )}

      {selectedTicket && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="w-full max-w-sm rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="font-mono text-base font-bold text-slate-900">{selectedTicket.ticketSerial}</h2>
              <button
                type="button"
                onClick={() => setSelectedTicket(null)}
                className="rounded-lg p-1 text-slate-500 hover:bg-slate-100 print:hidden"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <p className="mt-1 text-sm font-semibold text-slate-800">{selectedTicket.eventTitle}</p>
            <p className="text-xs text-slate-500">
              {selectedTicket.ticketTypeName} · {selectedTicket.attendeeName}
            </p>
            <p className="mt-0.5 text-xs text-slate-500">
              {formatEventDate(selectedTicket.eventStartAt, selectedTicket.eventTimezone)} · {selectedTicket.venueName}
            </p>

            <div className="my-5 flex min-h-56 items-center justify-center rounded-xl border border-slate-200 bg-slate-50 p-4">
              {qrLoading ? (
                <LoadingState label="Rendering QR..." />
              ) : qrObjectUrl ? (
                <img src={qrObjectUrl} alt={`QR for ${selectedTicket.ticketSerial}`} className="h-52 w-52" />
              ) : (
                <p className="text-xs text-rose-600">Unable to load QR image.</p>
              )}
            </div>

            <div className="space-y-2 print:hidden">
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => void copyPayload(selectedTicket)}
                  className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  {copiedId === selectedTicket.id ? <Check className="h-3.5 w-3.5 text-emerald-600" /> : <Copy className="h-3.5 w-3.5" />}
                  <span>{copiedId === selectedTicket.id ? 'Copied Code' : 'Copy QR Code'}</span>
                </button>
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <Printer className="h-3.5 w-3.5" /> Print Pass
                </button>
              </div>
              {qrObjectUrl && (
                <a
                  href={qrObjectUrl}
                  download={`ticket-${selectedTicket.ticketSerial}.png`}
                  className="flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
                >
                  <Download className="h-4 w-4" /> Download QR PNG
                </a>
              )}
            </div>
          </div>
        </div>
      )}

      {transferTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold text-slate-900">Transfer Digital Ticket</h2>
              <button type="button" onClick={() => setTransferTarget(null)} className="rounded-lg p-1 text-slate-500 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>
            <p className="mt-1 text-xs text-slate-600">
              Transferring <span className="font-mono font-semibold">{transferTarget.ticketSerial}</span> ({transferTarget.eventTitle}) invalidates your current QR code and issues a new signed QR pass to the recipient.
            </p>
            <form onSubmit={(e) => transferMutation.mutate(e)} className="mt-4 space-y-3">
              <div>
                <label className="block text-xs font-semibold text-slate-700">Recipient Registered Email</label>
                <input
                  type="email"
                  required
                  value={recipientEmail}
                  onChange={(e) => setRecipientEmail(e.target.value)}
                  placeholder="friend@example.com"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                />
              </div>
              <button
                type="submit"
                disabled={transferMutation.isPending}
                className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                {transferMutation.isPending ? 'Transferring...' : 'Confirm Ticket Transfer'}
              </button>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
