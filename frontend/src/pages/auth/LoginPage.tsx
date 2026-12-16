import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Eye, EyeOff, LogIn, ShieldCheck } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { getApiErrorMessage } from '../../lib/apiClient';
import { resolvePostLoginDestination } from '../../components/auth/RouteGuards';

const loginSchema = z.object({
  email: z.string().email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required'),
});

type LoginFormValues = z.infer<typeof loginSchema>;

export function LoginPage() {
  const { user, isAuthenticated, isLoading, login, verifyTwoFactor } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [serverError, setServerError] = useState<string | null>(null);
  const [showPassword, setShowPassword] = useState(false);

  const [challengeToken, setChallengeToken] = useState<string | null>(null);
  const [twoFactorMethod, setTwoFactorMethod] = useState<string>('EMAIL_OTP');
  const [otpCode, setOtpCode] = useState('');
  const [verifying2fa, setVerifying2fa] = useState(false);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  });

  const from = (location.state as { from?: string } | null)?.from;

  useEffect(() => {
    if (!isLoading && isAuthenticated && user && !challengeToken) {
      navigate(resolvePostLoginDestination(user.role, from), { replace: true });
    }
  }, [isLoading, isAuthenticated, user, challengeToken, from, navigate]);

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null);
    try {
      const authRes = await login(values.email, values.password);
      if (authRes.twoFactorRequired && authRes.challengeToken) {
        setChallengeToken(authRes.challengeToken);
        setTwoFactorMethod(authRes.twoFactorMethod || 'EMAIL_OTP');
        return;
      }
      if (authRes.user) {
        navigate(resolvePostLoginDestination(authRes.user.role, from), { replace: true });
      }
    } catch (err) {
      setServerError(getApiErrorMessage(err));
    }
  };

  const handleVerifyTwoFactor = async (e: FormEvent) => {
    e.preventDefault();
    if (!challengeToken) return;
    setServerError(null);
    setVerifying2fa(true);
    try {
      const loggedInUser = await verifyTwoFactor(challengeToken, otpCode);
      navigate(resolvePostLoginDestination(loggedInUser.role, from), { replace: true });
    } catch (err) {
      setServerError(getApiErrorMessage(err));
    } finally {
      setVerifying2fa(false);
    }
  };

  if (challengeToken) {
    return (
      <div className="mx-auto max-w-md px-4 py-14">
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-xs">
          <div className="flex items-center gap-2 text-indigo-600">
            <ShieldCheck className="h-5 w-5" />
            <span className="text-xs font-bold uppercase tracking-wider">Two-Factor Verification</span>
          </div>
          <h1 className="mt-2 text-2xl font-bold text-slate-900">Enter 6-Digit Security Code</h1>
          <p className="mt-1 text-sm text-slate-600">
            {twoFactorMethod === 'TOTP'
              ? 'Open your Authenticator app and enter the current 6-digit code.'
              : 'We emailed a 6-digit verification code to your email address.'}
          </p>

          {serverError && (
            <div className="mt-4 rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700" role="alert">
              {serverError}
            </div>
          )}

          <form onSubmit={handleVerifyTwoFactor} className="mt-6 space-y-4">
            <div>
              <label htmlFor="otpCode" className="block text-sm font-medium text-slate-700">
                Verification Code
              </label>
              <input
                id="otpCode"
                type="text"
                inputMode="numeric"
                pattern="\d{6}"
                maxLength={6}
                required
                value={otpCode}
                onChange={(e) => setOtpCode(e.target.value)}
                placeholder="000000"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-center font-mono text-lg tracking-widest focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <button
              type="submit"
              disabled={verifying2fa}
              className="w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              {verifying2fa ? 'Verifying...' : 'Verify & Sign In'}
            </button>

            <button
              type="button"
              onClick={() => {
                setChallengeToken(null);
                setOtpCode('');
                setServerError(null);
              }}
              className="w-full text-center text-xs font-semibold text-slate-500 hover:text-slate-700"
            >
              Back to password sign-in
            </button>
          </form>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-xs">
        <div className="flex items-center gap-2 text-indigo-600">
          <LogIn className="h-5 w-5" />
          <span className="text-xs font-bold uppercase tracking-wider">EventSphere Access</span>
        </div>
        <h1 className="mt-2 text-2xl font-bold text-slate-900">Sign in to your account</h1>
        <p className="mt-1 text-sm text-slate-600">
          Access your tickets, bookings, or organizer &amp; staff portals.
        </p>

        {serverError && (
          <div className="mt-4 rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700" role="alert">
            {serverError}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} className="mt-6 space-y-4">
          <div>
            <label htmlFor="email" className="block text-sm font-medium text-slate-700">
              Email address
            </label>
            <input
              id="email"
              type="email"
              autoComplete="email"
              {...register('email')}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
            {errors.email && <p className="mt-1 text-xs text-rose-600">{errors.email.message}</p>}
          </div>

          <div>
            <div className="flex items-center justify-between">
              <label htmlFor="password" className="block text-sm font-medium text-slate-700">
                Password
              </label>
              <Link to="/forgot-password" className="text-xs font-semibold text-indigo-600 hover:text-indigo-700">
                Forgot password?
              </Link>
            </div>
            <div className="relative mt-1">
              <input
                id="password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                {...register('password')}
                className="w-full rounded-lg border border-slate-300 py-2 pl-3 pr-10 text-sm focus:border-indigo-500 focus:outline-none"
              />
              <button
                type="button"
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                onClick={() => setShowPassword((v) => !v)}
                className="absolute inset-y-0 right-0 flex items-center px-3 text-slate-400 hover:text-slate-600"
              >
                {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
            {errors.password && <p className="mt-1 text-xs text-rose-600">{errors.password.message}</p>}
          </div>

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            {isSubmitting ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-slate-600">
          Don&apos;t have an account?{' '}
          <Link to="/register" className="font-semibold text-indigo-600 hover:text-indigo-700">
            Create one
          </Link>
        </p>
      </div>
    </div>
  );
}
