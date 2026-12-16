import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, AttendanceStats, CheckinVerifyResponse } from '../../types/api';
import { StatCard } from '../../components/ui/Feedback';
import { QrScannerWidget } from '../../components/checkin/QrScannerWidget';

export function QrScannerPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const queryClient = useQueryClient();
  const [scanOutcome, setScanOutcome] = useState<{
    ok: boolean;
    title: string;
    detail: string;
    data?: CheckinVerifyResponse;
  } | null>(null);

  const statsQuery = useQuery({
    queryKey: ['checkin', 'stats', eventId],
    enabled: Boolean(eventId),
    refetchInterval: 10000,
    queryFn: async () => (await apiClient.get<ApiResponse<AttendanceStats>>(`/checkin/events/${eventId}/stats`)).data.data,
  });

  const verifyMutation = useMutation({
    mutationFn: async (qrCode: string) => {
      const res = await apiClient.post<ApiResponse<CheckinVerifyResponse>>('/checkin/verify', {
        eventId,
        qrCode: qrCode.trim(),
      });
      return res.data.data;
    },
    onSuccess: (data) => {
      setScanOutcome({
        ok: true,
        title: `Checked In: ${data.ticketSerial}`,
        detail: `${data.attendeeName || 'Attendee'} (${data.ticketTypeName || 'Ticket'})`,
        data,
      });
      void queryClient.invalidateQueries({ queryKey: ['checkin', 'stats', eventId] });
      void queryClient.invalidateQueries({ queryKey: ['checkin', 'history', eventId] });
    },
    onError: (err) => {
      setScanOutcome({
        ok: false,
        title: 'Check-In Rejected',
        detail: getApiErrorMessage(err),
      });
    },
  });

  const stats = statsQuery.data;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Gate QR Scanner</h1>
        <p className="text-sm text-slate-600">
          Scan attendee QR passes via live webcam, uploaded QR PNG image, or USB/manual payload.
        </p>
      </div>

      <div className="grid gap-4 sm:grid-cols-4">
        <StatCard label="Total Issued" value={stats?.totalIssued ?? 0} />
        <StatCard label="Checked In" value={stats?.checkedInCount ?? 0} />
        <StatCard label="Remaining Valid" value={stats?.remainingValid ?? 0} />
        <StatCard label="Check-In Rate" value={`${stats?.checkInRatePercent ?? 0}%`} />
      </div>

      <QrScannerWidget
        isPending={verifyMutation.isPending}
        onScanCode={(code) => verifyMutation.mutate(code)}
        scanOutcome={scanOutcome}
      />
    </div>
  );
}
