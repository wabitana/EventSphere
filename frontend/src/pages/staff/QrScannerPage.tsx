import { useEffect, useRef, useState, type FormEvent } from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Camera, CheckCircle2, QrCode, StopCircle, XCircle } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, AttendanceStats, CheckinVerifyResponse } from '../../types/api';
import { StatCard } from '../../components/ui/Feedback';

export function QrScannerPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const queryClient = useQueryClient();

  const [qrInput, setQrInput] = useState('');
  const [scanOutcome, setScanOutcome] = useState<{ ok: boolean; title: string; detail: string } | null>(null);
  const [cameraActive, setCameraActive] = useState(false);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);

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
      });
      setQrInput('');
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

  const stopCamera = () => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setCameraActive(false);
  };

  useEffect(() => {
    return () => stopCamera();
  }, []);

  const startCamera = async () => {
    if (!navigator.mediaDevices?.getUserMedia) {
      setScanOutcome({ ok: false, title: 'Camera unavailable', detail: 'Use manual or USB scanner input below.' });
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      streamRef.current = stream;
      setCameraActive(true);
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
      }

      const DetectorCtor = (window as unknown as { BarcodeDetector?: new (opts: { formats: string[] }) => { detect: (src: HTMLVideoElement) => Promise<{ rawValue: string }[]> } }).BarcodeDetector;
      if (DetectorCtor) {
        const detector = new DetectorCtor({ formats: ['qr_code'] });
        const scanTick = async () => {
          if (!streamRef.current || !videoRef.current) return;
          try {
            const codes = await detector.detect(videoRef.current);
            if (codes.length > 0 && codes[0].rawValue && !verifyMutation.isPending) {
              verifyMutation.mutate(codes[0].rawValue);
              stopCamera();
              return;
            }
          } catch {
            // ignore transient frame read errors
          }
          requestAnimationFrame(() => void scanTick());
        };
        requestAnimationFrame(() => void scanTick());
      }
    } catch {
      setScanOutcome({ ok: false, title: 'Camera permission denied', detail: 'Use manual QR payload verification below.' });
    }
  };

  const handleManualSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (qrInput.trim()) {
      verifyMutation.mutate(qrInput);
    }
  };

  const stats = statsQuery.data;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Gate QR Scanner</h1>
        <p className="text-sm text-slate-600">Validate digital tickets atomically with duplicate-scan protection.</p>
      </div>

      <div className="grid gap-4 sm:grid-cols-4">
        <StatCard label="Total Issued" value={stats?.totalIssued ?? 0} />
        <StatCard label="Checked In" value={stats?.checkedInCount ?? 0} />
        <StatCard label="Remaining Valid" value={stats?.remainingValid ?? 0} />
        <StatCard label="Check-In Rate" value={`${(stats?.checkInRatePercent ?? 0).toFixed(1)}%`} />
      </div>

      {scanOutcome && (
        <div
          role="status"
          className={`flex items-start gap-3 rounded-2xl border p-5 ${
            scanOutcome.ok
              ? 'border-emerald-300 bg-emerald-50 text-emerald-900'
              : 'border-rose-300 bg-rose-50 text-rose-900'
          }`}
        >
          {scanOutcome.ok ? (
            <CheckCircle2 className="mt-0.5 h-6 w-6 shrink-0 text-emerald-600" />
          ) : (
            <XCircle className="mt-0.5 h-6 w-6 shrink-0 text-rose-600" />
          )}
          <div>
            <p className="text-base font-bold">{scanOutcome.title}</p>
            <p className="text-sm">{scanOutcome.detail}</p>
          </div>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-6">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-bold text-slate-900">Camera Scanner</h2>
            {cameraActive ? (
              <button type="button" onClick={stopCamera} className="inline-flex items-center gap-1.5 rounded-lg bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white">
                <StopCircle className="h-4 w-4" /> Stop Camera
              </button>
            ) : (
              <button type="button" onClick={() => void startCamera()} className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white">
                <Camera className="h-4 w-4" /> Start Camera
              </button>
            )}
          </div>
          <div className="mt-4 flex h-64 items-center justify-center overflow-hidden rounded-xl bg-slate-950">
            {cameraActive ? (
              <video ref={videoRef} autoPlay playsInline muted className="h-full w-full object-cover" />
            ) : (
              <p className="px-4 text-center text-xs text-slate-400">
                Click &ldquo;Start Camera&rdquo; to scan QR passes, or use hardware/manual verification.
              </p>
            )}
          </div>
        </div>

        <form onSubmit={handleManualSubmit} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <QrCode className="h-4 w-4 text-indigo-600" /> Verify Ticket Payload
          </h2>
          <p className="text-xs text-slate-500">
            Paste or scan the cryptographic QR string (<code>EST1....</code>) from a hardware scanner or ticket.
          </p>
          <textarea
            rows={4}
            required
            value={qrInput}
            onChange={(e) => setQrInput(e.target.value)}
            placeholder="EST1.ES-TKT-..."
            className="w-full rounded-lg border border-slate-300 p-3 font-mono text-xs"
          />
          <button
            type="submit"
            disabled={verifyMutation.isPending}
            className="w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            {verifyMutation.isPending ? 'Verifying...' : 'Verify & Check In'}
          </button>
        </form>
      </div>
    </div>
  );
}
