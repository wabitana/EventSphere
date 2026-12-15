import { useEffect, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, MailCheck } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';

export function VerifyEmailPage() {
  const [searchParams] = useSearchParams();
  const [token, setToken] = useState(searchParams.get('token') || '');
  const [resendEmail, setResendEmail] = useState('');
  const [status, setStatus] = useState<'idle' | 'verifying' | 'success' | 'error'>('idle');
  const [message, setMessage] = useState<string | null>(null);

  const verify = async (rawToken: string) => {
    setStatus('verifying');
    setMessage(null);
    try {
      await apiClient.post('/auth/verify-email', { token: rawToken });
      setStatus('success');
      setMessage('Your email has been verified. You can now sign in.');
    } catch (err) {
      setStatus('error');
      setMessage(getApiErrorMessage(err));
    }
  };

  useEffect(() => {
    const initial = searchParams.get('token');
    if (initial) {
      void verify(initial);
    }
  }, [searchParams]);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (token.trim()) {
      void verify(token.trim());
    }
  };

  const handleResend = async (e: FormEvent) => {
    e.preventDefault();
    if (!resendEmail.trim()) return;
    try {
      await apiClient.post('/auth/resend-verification', { email: resendEmail.trim() });
      setMessage('If your account is unverified, a fresh verification email has been dispatched.');
    } catch (err) {
      setMessage(getApiErrorMessage(err));
    }
  };

  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-xs">
        <MailCheck className="h-7 w-7 text-indigo-600" />
        <h1 className="mt-3 text-2xl font-bold text-slate-900">Verify Email</h1>

        {status === 'success' ? (
          <div className="mt-4 rounded-xl bg-emerald-50 p-4 text-emerald-800">
            <div className="flex items-center gap-2 font-semibold">
              <CheckCircle2 className="h-5 w-5" />
              <span>Verified!</span>
            </div>
            <p className="mt-1 text-sm">{message}</p>
            <Link
              to="/login"
              className="mt-4 inline-block rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white"
            >
              Sign In
            </Link>
          </div>
        ) : (
          <>
            {message && (
              <p className="mt-3 rounded-lg bg-slate-100 p-3 text-sm text-slate-700">{message}</p>
            )}
            <form onSubmit={handleSubmit} className="mt-5 space-y-3">
              <label className="block text-sm font-medium text-slate-700">Verification Token</label>
              <input
                value={token}
                onChange={(e) => setToken(e.target.value)}
                required
                placeholder="Paste verification token..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
              <button
                type="submit"
                disabled={status === 'verifying'}
                className="w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                {status === 'verifying' ? 'Verifying...' : 'Verify Email'}
              </button>
            </form>

            <form onSubmit={handleResend} className="mt-6 border-t border-slate-200 pt-5 space-y-2">
              <label className="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Resend Verification Link
              </label>
              <div className="flex gap-2">
                <input
                  type="email"
                  value={resendEmail}
                  onChange={(e) => setResendEmail(e.target.value)}
                  placeholder="you@example.com"
                  className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
                <button
                  type="submit"
                  className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Resend
                </button>
              </div>
            </form>
          </>
        )}
      </div>
    </div>
  );
}
