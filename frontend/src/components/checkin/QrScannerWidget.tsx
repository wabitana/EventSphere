import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from 'react';
import jsQR from 'jsqr';
import { Camera, CheckCircle2, ImageUp, QrCode, StopCircle, Volume2, VolumeX, XCircle } from 'lucide-react';
import type { CheckinVerifyResponse } from '../../types/api';

interface QrScannerWidgetProps {
  isPending: boolean;
  onScanCode: (rawPayload: string) => void;
  scanOutcome: { ok: boolean; title: string; detail: string; data?: CheckinVerifyResponse } | null;
}

function playBeep(success: boolean) {
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.value = success ? 880 : 240;
    gain.gain.value = 0.08;
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + (success ? 0.14 : 0.25));
  } catch {
    // ignore audio restriction
  }
}

export function QrScannerWidget({ isPending, onScanCode, scanOutcome }: QrScannerWidgetProps) {
  const [qrInput, setQrInput] = useState('');
  const [cameraActive, setCameraActive] = useState(false);
  const [soundEnabled, setSoundEnabled] = useState(true);
  const [localError, setLocalError] = useState<string | null>(null);

  const videoRef = useRef<HTMLVideoElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const rafRef = useRef<number | null>(null);
  const lastOutcomeRef = useRef<typeof scanOutcome>(null);

  useEffect(() => {
    if (scanOutcome && scanOutcome !== lastOutcomeRef.current) {
      lastOutcomeRef.current = scanOutcome;
      if (soundEnabled) {
        playBeep(scanOutcome.ok);
      }
      if (scanOutcome.ok) {
        setQrInput('');
      }
    }
  }, [scanOutcome, soundEnabled]);

  const stopCamera = () => {
    if (rafRef.current !== null) {
      cancelAnimationFrame(rafRef.current);
      rafRef.current = null;
    }
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setCameraActive(false);
  };

  useEffect(() => () => stopCamera(), []);

  const startCamera = async () => {
    setLocalError(null);
    if (!navigator.mediaDevices?.getUserMedia) {
      setLocalError('Webcam is unavailable in this browser. Upload a QR PNG/JPG image or paste the QR payload below.');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      streamRef.current = stream;
      setCameraActive(true);
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
        await videoRef.current.play().catch(() => {});
      }

      const scanFrame = () => {
        const video = videoRef.current;
        const canvas = canvasRef.current;
        if (!streamRef.current || !video || !canvas) return;
        if (video.readyState === video.HAVE_ENOUGH_DATA && video.videoWidth > 0) {
          canvas.width = video.videoWidth;
          canvas.height = video.videoHeight;
          const ctx = canvas.getContext('2d', { willReadFrequently: true });
          if (ctx) {
            ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
            const imgData = ctx.getImageData(0, 0, canvas.width, canvas.height);
            const decoded = jsQR(imgData.data, imgData.width, imgData.height, { inversionAttempts: 'dontInvert' });
            if (decoded?.data && !isPending) {
              stopCamera();
              onScanCode(decoded.data);
              return;
            }
          }
        }
        rafRef.current = requestAnimationFrame(scanFrame);
      };

      rafRef.current = requestAnimationFrame(scanFrame);
    } catch {
      setLocalError('Camera permission denied or no camera detected. Use QR image upload or manual entry below.');
    }
  };

  const handleImageUpload = (e: ChangeEvent<HTMLInputElement>) => {
    setLocalError(null);
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const canvas = document.createElement('canvas');
        canvas.width = img.width;
        canvas.height = img.height;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          setLocalError('Unable to process uploaded QR image.');
          return;
        }
        ctx.drawImage(img, 0, 0);
        const imgData = ctx.getImageData(0, 0, canvas.width, canvas.height);
        const decoded = jsQR(imgData.data, imgData.width, imgData.height);
        if (!decoded?.data) {
          setLocalError('No valid QR code found inside the uploaded image. Try a clearer QR ticket PNG.');
          return;
        }
        onScanCode(decoded.data);
      };
      img.onerror = () => setLocalError('Invalid image file selected.');
      if (typeof reader.result === 'string') {
        img.src = reader.result;
      }
    };
    reader.readAsDataURL(file);
  };

  const handleManualSubmit = (e: FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    if (qrInput.trim()) {
      onScanCode(qrInput.trim());
    }
  };

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <Camera className="h-5 w-5 text-indigo-600" />
            Camera &amp; QR Image Scanner
          </h2>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setSoundEnabled((s) => !s)}
              title={soundEnabled ? 'Mute scan beep' : 'Enable scan beep'}
              className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50"
            >
              {soundEnabled ? <Volume2 className="h-4 w-4" /> : <VolumeX className="h-4 w-4" />}
            </button>
            {cameraActive ? (
              <button
                type="button"
                onClick={stopCamera}
                className="inline-flex items-center gap-1.5 rounded-lg bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-rose-700"
              >
                <StopCircle className="h-4 w-4" /> Stop Camera
              </button>
            ) : (
              <button
                type="button"
                onClick={() => void startCamera()}
                className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
              >
                <Camera className="h-4 w-4" /> Start Camera
              </button>
            )}
          </div>
        </div>

        <div className="relative flex min-h-60 items-center justify-center overflow-hidden rounded-xl border border-slate-200 bg-slate-950">
          <video ref={videoRef} autoPlay playsInline muted className={`h-60 w-full object-cover ${cameraActive ? '' : 'hidden'}`} />
          <canvas ref={canvasRef} className="hidden" />
          {!cameraActive && (
            <div className="px-6 text-center text-xs text-slate-400">
              <QrCode className="mx-auto mb-2 h-8 w-8 text-slate-500" />
              Start your webcam to scan an attendee&apos;s QR pass live, or upload their downloaded QR PNG below.
            </div>
          )}
        </div>

        <label className="flex cursor-pointer items-center justify-center gap-2 rounded-xl border border-dashed border-indigo-300 bg-indigo-50/50 px-4 py-3 text-xs font-semibold text-indigo-700 hover:bg-indigo-50">
          <ImageUp className="h-4 w-4" />
          <span>Upload Attendee QR Ticket Image (PNG / JPG)</span>
          <input type="file" accept="image/*" onChange={handleImageUpload} className="hidden" />
        </label>

        {localError && (
          <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs font-medium text-amber-800">
            {localError}
          </div>
        )}
      </div>

      <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <QrCode className="h-5 w-5 text-indigo-600" />
          Manual / USB Scanner Verification
        </h2>
        <form onSubmit={handleManualSubmit} className="space-y-3">
          <textarea
            rows={4}
            value={qrInput}
            onChange={(e) => setQrInput(e.target.value)}
            placeholder="Paste scanned QR payload (EST1....) from attendee pass or USB barcode scanner..."
            className="w-full rounded-xl border border-slate-300 p-3 font-mono text-xs focus:border-indigo-500 focus:outline-none"
          />
          <button
            type="submit"
            disabled={!qrInput.trim() || isPending}
            className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            {isPending ? 'Verifying & Recording Attendance...' : 'Verify Ticket & Record Attendance'}
          </button>
        </form>

        {scanOutcome && (
          <div
            className={`rounded-xl border p-4 ${
              scanOutcome.ok
                ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
                : 'border-rose-200 bg-rose-50 text-rose-900'
            }`}
          >
            <div className="flex items-center gap-2 font-bold">
              {scanOutcome.ok ? (
                <CheckCircle2 className="h-5 w-5 text-emerald-600" />
              ) : (
                <XCircle className="h-5 w-5 text-rose-600" />
              )}
              <span>{scanOutcome.title}</span>
            </div>
            <p className="mt-1 text-sm">{scanOutcome.detail}</p>
          </div>
        )}
      </div>
    </div>
  );
}
