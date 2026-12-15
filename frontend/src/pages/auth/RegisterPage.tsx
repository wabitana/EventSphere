import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { CheckCircle2, UserPlus } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import type { ApiResponse, RegisterResponse } from '../../types/api';

const registerSchema = z
  .object({
    fullName: z.string().min(2, 'Full name must be at least 2 characters').max(150),
    email: z.string().email('Enter a valid email address'),
    phone: z.string().max(32).optional(),
    password: z.string().min(8, 'Password must be at least 8 characters').max(72),
    accountType: z.enum(['ATTENDEE', 'ORGANIZER']),
    organizationName: z.string().max(200).optional(),
    organizationBio: z.string().max(2000).optional(),
    websiteUrl: z.string().max(500).optional(),
  })
  .refine(
    (data) => data.accountType !== 'ORGANIZER' || (data.organizationName && data.organizationName.trim().length >= 2),
    {
      message: 'Organization name is required for organizer accounts',
      path: ['organizationName'],
    }
  );

type RegisterFormValues = z.infer<typeof registerSchema>;

export function RegisterPage() {
  const [serverError, setServerError] = useState<string | null>(null);
  const [registered, setRegistered] = useState<RegisterResponse | null>(null);

  const {
    register,
    watch,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { accountType: 'ATTENDEE' },
  });

  const accountType = watch('accountType');

  const onSubmit = async (values: RegisterFormValues) => {
    setServerError(null);
    try {
      const res = await apiClient.post<ApiResponse<RegisterResponse>>('/auth/register', values);
      setRegistered(res.data.data);
    } catch (err) {
      setServerError(getApiErrorMessage(err));
    }
  };

  if (registered) {
    return (
      <div className="mx-auto max-w-md px-4 py-14">
        <div className="rounded-2xl border border-emerald-200 bg-white p-8 text-center shadow-xs">
          <CheckCircle2 className="mx-auto h-10 w-10 text-emerald-600" />
          <h1 className="mt-3 text-2xl font-bold text-slate-900">Check your email</h1>
          <p className="mt-2 text-sm text-slate-600">
            We registered <span className="font-semibold text-slate-900">{registered.email}</span>. Please verify your
            email address before signing in.
          </p>
          <div className="mt-6 flex flex-col gap-2">
            <Link
              to="/verify-email"
              className="rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              Verify with Token
            </Link>
            <Link to="/login" className="text-sm font-semibold text-indigo-600">
              Return to Sign In
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-lg px-4 py-12">
      <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-xs">
        <div className="flex items-center gap-2 text-indigo-600">
          <UserPlus className="h-5 w-5" />
          <span className="text-xs font-bold uppercase tracking-wider">Create Account</span>
        </div>
        <h1 className="mt-2 text-2xl font-bold text-slate-900">Join EventSphere</h1>

        {serverError && (
          <div className="mt-4 rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700" role="alert">
            {serverError}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} className="mt-6 space-y-4">
          <div className="grid grid-cols-2 gap-3">
            {(['ATTENDEE', 'ORGANIZER'] as const).map((role) => (
              <label
                key={role}
                className={`cursor-pointer rounded-xl border p-3 text-center text-sm font-semibold transition ${
                  accountType === role
                    ? 'border-indigo-600 bg-indigo-50 text-indigo-700'
                    : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                }`}
              >
                <input type="radio" value={role} {...register('accountType')} className="sr-only" />
                {role === 'ATTENDEE' ? 'Attendee' : 'Event Organizer'}
              </label>
            ))}
          </div>

          <div>
            <label htmlFor="fullName" className="block text-sm font-medium text-slate-700">
              Full Name
            </label>
            <input
              id="fullName"
              {...register('fullName')}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            {errors.fullName && <p className="mt-1 text-xs text-rose-600">{errors.fullName.message}</p>}
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="email" className="block text-sm font-medium text-slate-700">
                Email
              </label>
              <input
                id="email"
                type="email"
                {...register('email')}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
              {errors.email && <p className="mt-1 text-xs text-rose-600">{errors.email.message}</p>}
            </div>
            <div>
              <label htmlFor="phone" className="block text-sm font-medium text-slate-700">
                Phone (optional)
              </label>
              <input
                id="phone"
                {...register('phone')}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div>
            <label htmlFor="password" className="block text-sm font-medium text-slate-700">
              Password
            </label>
            <input
              id="password"
              type="password"
              {...register('password')}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            {errors.password && <p className="mt-1 text-xs text-rose-600">{errors.password.message}</p>}
          </div>

          {accountType === 'ORGANIZER' && (
            <div className="space-y-4 rounded-xl border border-indigo-100 bg-indigo-50/40 p-4">
              <div>
                <label htmlFor="organizationName" className="block text-sm font-medium text-slate-700">
                  Organization Name
                </label>
                <input
                  id="organizationName"
                  {...register('organizationName')}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                />
                {errors.organizationName && (
                  <p className="mt-1 text-xs text-rose-600">{errors.organizationName.message}</p>
                )}
              </div>
              <div>
                <label htmlFor="websiteUrl" className="block text-sm font-medium text-slate-700">
                  Website URL (optional)
                </label>
                <input
                  id="websiteUrl"
                  {...register('websiteUrl')}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="organizationBio" className="block text-sm font-medium text-slate-700">
                  Organization Bio (optional)
                </label>
                <textarea
                  id="organizationBio"
                  rows={2}
                  {...register('organizationBio')}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                />
              </div>
            </div>
          )}

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            {isSubmitting ? 'Creating account...' : 'Create Account'}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-slate-600">
          Already registered?{' '}
          <Link to="/login" className="font-semibold text-indigo-600">
            Sign in
          </Link>
        </p>
      </div>
    </div>
  );
}
