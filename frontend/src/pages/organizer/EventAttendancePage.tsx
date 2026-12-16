import { useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Download, Printer, Search, Users } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatEventDate } from '../../lib/format';
import type { ApiResponse, AttendanceSheet, CheckinLog, CheckinVerifyResponse, PagedResponse } from '../../types/api';
import { EmptyState, ErrorState, LoadingState, StatCard, StatusBadge } from '../../components/ui/Feedback';
import { QrScannerWidget } from '../../components/checkin/QrScannerWidget';

export function EventAttendancePage() {
  const { eventId } = useParams<{ eventId: string }>();
  const queryClient = useQueryClient();

  const [filterStatus, setFilterStatus] = useState<'ALL' | 'USED' | 'VALID'>('ALL');
  const [searchTerm, setSearchTerm] = useState('');
  const [exportErr, setExportErr] = useState<string | null>(null);
  const [scanOutcome, setScanOutcome] = useState<{
    ok: boolean;
    title: string;
    detail: string;
    data?: CheckinVerifyResponse;
  } | null>(null);

  const sheetQuery = useQuery({
    queryKey: ['checkin', 'attendance-sheet', eventId],
    enabled: Boolean(eventId),
    refetchInterval: 8000,
    queryFn: async () =>
      (await apiClient.get<ApiResponse<AttendanceSheet>>(`/checkin/events/${eventId}/attendance-sheet`)).data.data,
  });

  const historyQuery = useQuery({
    queryKey: ['checkin', 'history', eventId],
    enabled: Boolean(eventId),
    refetchInterval: 8000,
    queryFn: async () =>
      (await apiClient.get<ApiResponse<PagedResponse<CheckinLog>>>(`/checkin/events/${eventId}/history?size=10`)).data.data,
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
        title: `Attendance Recorded: ${data.ticketSerial}`,
        detail: `${data.attendeeName || 'Attendee'} (${data.ticketTypeName || 'Ticket'}) checked in.`,
        data,
      });
      void queryClient.invalidateQueries({ queryKey: ['checkin', 'attendance-sheet', eventId] });
      void queryClient.invalidateQueries({ queryKey: ['checkin', 'history', eventId] });
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'attendees', eventId] });
    },
    onError: (err) => {
      setScanOutcome({
        ok: false,
        title: 'QR Scan Rejected',
        detail: getApiErrorMessage(err),
      });
    },
  });

  const handleDownloadCsv = async () => {
    if (!eventId) return;
    setExportErr(null);
    try {
      const res = await apiClient.get<Blob>(`/checkin/events/${eventId}/attendance-export`, {
        responseType: 'blob',
      });
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = `attendance-${sheetQuery.data?.eventSlug || eventId}.csv`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setExportErr(getApiErrorMessage(err));
    }
  };

  const sheet = sheetQuery.data;

  const filteredRecords = useMemo(() => {
    if (!sheet) return [];
    const term = searchTerm.trim().toLowerCase();
    return sheet.records.filter((r) => {
      if (filterStatus !== 'ALL' && r.status !== filterStatus) return false;
      if (!term) return true;
      return (
        r.attendeeName.toLowerCase().includes(term) ||
        r.attendeeEmail.toLowerCase().includes(term) ||
        r.ticketSerial.toLowerCase().includes(term) ||
        r.ticketTypeName.toLowerCase().includes(term)
      );
    });
  }, [sheet, filterStatus, searchTerm]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 print:hidden">
        <div>
          <Link to="/organizer/events" className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600 hover:text-indigo-700">
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Manage Events
          </Link>
          <h1 className="mt-1 text-2xl font-bold text-slate-900">
            QR Check-In &amp; Generated Attendance
          </h1>
          <p className="text-sm text-slate-600">
            {sheet ? `${sheet.eventTitle} · Scan attendee QR passes to mark live attendance and export reports.` : 'Scan digital QR passes and generate attendance logs.'}
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => void handleDownloadCsv()}
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            <Download className="h-4 w-4" /> Export Attendance CSV
          </button>
          <button
            type="button"
            onClick={() => window.print()}
            className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Printer className="h-4 w-4" /> Print Attendance Sheet
          </button>
        </div>
      </div>

      {exportErr && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{exportErr}</div>}

      <div className="grid gap-4 sm:grid-cols-4">
        <StatCard label="Total Issued Passes" value={sheet?.summary.totalIssued ?? 0} />
        <StatCard label="Present (Checked In)" value={sheet?.summary.checkedInCount ?? 0} />
        <StatCard label="Pending Arrival" value={sheet?.summary.remainingValid ?? 0} />
        <StatCard label="Attendance Rate" value={`${sheet?.summary.checkInRatePercent ?? 0}%`} />
      </div>

      {sheet && sheet.tierBreakdown.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-3 flex items-center gap-2 text-sm font-bold text-slate-900">
            <Users className="h-4 w-4 text-indigo-600" /> Attendance Progress by Ticket Tier
          </h2>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {sheet.tierBreakdown.map((tier) => (
              <div key={tier.ticketTypeName} className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
                <div className="flex items-center justify-between text-xs font-semibold">
                  <span className="text-slate-900">{tier.ticketTypeName}</span>
                  <span className="text-indigo-600">
                    {tier.checkedInCount}/{tier.totalIssued} ({tier.attendanceRatePercent}%)
                  </span>
                </div>
                <div className="mt-2 h-2 overflow-hidden rounded-full bg-slate-200">
                  <div
                    className="h-full rounded-full bg-indigo-600 transition-all"
                    style={{ width: `${Math.min(100, tier.attendanceRatePercent)}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="print:hidden">
        <QrScannerWidget
          isPending={verifyMutation.isPending}
          onScanCode={(code) => verifyMutation.mutate(code)}
          scanOutcome={scanOutcome}
        />
      </div>

      <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-bold text-slate-900">Generated Attendance Register</h2>
            {sheet && (
              <p className="text-xs text-slate-500">
                Generated {formatEventDate(sheet.generatedAt, sheet.eventTimezone)} ({sheet.eventTimezone})
              </p>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2 print:hidden">
            <div className="relative">
              <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-slate-400" />
              <input
                type="text"
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                placeholder="Search attendee or serial..."
                className="rounded-lg border border-slate-300 py-1.5 pl-8 pr-3 text-xs focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <select
              value={filterStatus}
              onChange={(e) => setFilterStatus(e.target.value as 'ALL' | 'USED' | 'VALID')}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-slate-700"
            >
              <option value="ALL">All Statuses</option>
              <option value="USED">Checked In Only</option>
              <option value="VALID">Not Checked In</option>
            </select>
          </div>
        </div>

        {sheetQuery.isLoading ? (
          <LoadingState label="Generating attendance register..." />
        ) : sheetQuery.isError ? (
          <ErrorState message={getApiErrorMessage(sheetQuery.error)} />
        ) : filteredRecords.length === 0 ? (
          <EmptyState title="No matching attendees" description="Issued tickets and recorded check-ins will appear here." />
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
                <tr>
                  <th className="px-3 py-2.5">Serial</th>
                  <th className="px-3 py-2.5">Attendee</th>
                  <th className="px-3 py-2.5">Email</th>
                  <th className="px-3 py-2.5">Tier</th>
                  <th className="px-3 py-2.5">Attendance</th>
                  <th className="px-3 py-2.5">Checked In Time</th>
                  <th className="px-3 py-2.5">Verified By</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {filteredRecords.map((r) => (
                  <tr key={r.ticketId}>
                    <td className="px-3 py-2.5 font-mono text-xs font-semibold">{r.ticketSerial}</td>
                    <td className="px-3 py-2.5 font-medium text-slate-900">{r.attendeeName}</td>
                    <td className="px-3 py-2.5 text-xs text-slate-600">{r.attendeeEmail}</td>
                    <td className="px-3 py-2.5 text-xs text-slate-600">{r.ticketTypeName}</td>
                    <td className="px-3 py-2.5">
                      {r.status === 'USED' ? (
                        <span className="inline-flex rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                          PRESENT
                        </span>
                      ) : (
                        <StatusBadge status={r.status} />
                      )}
                    </td>
                    <td className="px-3 py-2.5 text-xs text-slate-600">
                      {r.checkedInAt ? formatEventDate(r.checkedInAt, sheet?.eventTimezone) : '—'}
                    </td>
                    <td className="px-3 py-2.5 text-xs text-slate-600">{r.checkedInByName || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {historyQuery.data && historyQuery.data.content.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-6 print:hidden">
          <h2 className="text-base font-bold text-slate-900">Recent Scan Attempts</h2>
          <div className="mt-3 divide-y divide-slate-100 text-xs">
            {historyQuery.data.content.map((log) => (
              <div key={log.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
                <div className="flex items-center gap-2">
                  <StatusBadge status={log.result} />
                  <span className="font-mono font-semibold text-slate-800">{log.ticketSerial || 'Unmatched'}</span>
                  <span className="text-slate-600">{log.notes}</span>
                </div>
                <span className="text-slate-500">
                  {log.staffName} · {formatEventDate(log.scannedAt, sheet?.eventTimezone)}
                </span>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
