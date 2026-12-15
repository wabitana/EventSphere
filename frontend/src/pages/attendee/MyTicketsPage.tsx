import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Download, QrCode, X } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, IssuedTicket, PagedResponse } from '../../types/api';
import {
  EmptyState,
  ErrorState,
  LoadingState,
  PaginationControls,
  StatusBadge,
} from '../../components/ui/Feedback';

export function MyTicketsPage() {
  const [page, setPage] = useState(0);
  const [selectedTicket, setSelectedTicket] = useState<IssuedTicket | null>(null);
  const [qrObjectUrl, setQrObjectUrl] = useState<string | null>(null);
  const [qrLoading, setQrLoading] = useState(false);

  const query = useQuery({
    queryKey: ['tickets', 'me', page],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<PagedResponse<IssuedTicket>>>(`/tickets/me?page=${page}&size=10`);
      return res.data.data;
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

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">My Digital Tickets</h1>
        <p className="text-sm text-slate-600">Present your unique QR code at the event entrance for verification.</p>
      </div>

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
            {query.data.content.map((t) => (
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

                <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3">
                  <span className="text-xs text-slate-500">Booking {t.bookingReference}</span>
                  <button
                    type="button"
                    onClick={() => setSelectedTicket(t)}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                  >
                    <QrCode className="h-3.5 w-3.5" /> View QR Pass
                  </button>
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
              <h2 className="text-lg font-bold text-slate-900">{selectedTicket.ticketSerial}</h2>
              <button
                type="button"
                onClick={() => setSelectedTicket(null)}
                className="rounded-lg p-1 text-slate-500 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <p className="mt-1 text-sm font-medium text-slate-700">{selectedTicket.eventTitle}</p>
            <p className="text-xs text-slate-500">{selectedTicket.ticketTypeName}</p>

            <div className="my-5 flex min-h-56 items-center justify-center rounded-xl border border-slate-200 bg-slate-50 p-4">
              {qrLoading ? (
                <LoadingState label="Rendering QR..." />
              ) : qrObjectUrl ? (
                <img src={qrObjectUrl} alt={`QR for ${selectedTicket.ticketSerial}`} className="h-52 w-52" />
              ) : (
                <p className="text-xs text-rose-600">Unable to load QR image.</p>
              )}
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
      )}
    </div>
  );
}
