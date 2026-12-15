import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import { CheckCircle2, ShieldAlert, XCircle } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, Payment } from '../../types/api';

export function SandboxCheckoutPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const paymentReference = searchParams.get('ref') || '';
  const bookingReference = searchParams.get('booking') || '';
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const settleMutation = useMutation({
    mutationFn: async (succeed: boolean) => {
      setErrorMsg(null);
      const res = await apiClient.post<ApiResponse<Payment>>('/payments/sandbox/settle', {
        paymentReference,
        succeed,
      });
      return res.data.data;
    },
    onSuccess: (payment) => {
      if (payment.status === 'SUCCEEDED') {
        navigate('/attendee/tickets');
      } else {
        navigate('/attendee/bookings');
      }
    },
    onError: (err) => setErrorMsg(getApiErrorMessage(err)),
  });

  if (!paymentReference) {
    return (
      <div className="mx-auto max-w-lg px-4 py-16 text-center">
        <p className="text-sm text-rose-600">Missing sandbox payment reference.</p>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-lg px-4 py-16">
      <div className="rounded-2xl border border-amber-200 bg-white p-8 shadow-xs">
        <div className="flex items-center gap-2 text-amber-700">
          <ShieldAlert className="h-5 w-5" />
          <span className="text-xs font-bold uppercase tracking-wider">Isolated Sandbox Checkout</span>
        </div>
        <h1 className="mt-3 text-2xl font-bold text-slate-900">Complete Test Payment</h1>
        <p className="mt-2 text-sm text-slate-600">
          Booking <span className="font-mono font-semibold text-slate-900">{bookingReference}</span> &middot; Payment{' '}
          <span className="font-mono font-semibold text-slate-900">{paymentReference}</span>
        </p>

        {errorMsg && (
          <p className="mt-4 rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errorMsg}</p>
        )}

        <div className="mt-6 flex flex-col gap-3 sm:flex-row">
          <button
            type="button"
            disabled={settleMutation.isPending}
            onClick={() => settleMutation.mutate(true)}
            className="flex flex-1 items-center justify-center gap-2 rounded-xl bg-emerald-600 px-4 py-3 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
          >
            <CheckCircle2 className="h-4 w-4" />
            <span>Simulate Paid</span>
          </button>
          <button
            type="button"
            disabled={settleMutation.isPending}
            onClick={() => settleMutation.mutate(false)}
            className="flex flex-1 items-center justify-center gap-2 rounded-xl border border-rose-300 bg-rose-50 px-4 py-3 text-sm font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-50"
          >
            <XCircle className="h-4 w-4" />
            <span>Simulate Failed</span>
          </button>
        </div>
      </div>
    </div>
  );
}
