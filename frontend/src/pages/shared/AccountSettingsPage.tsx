import { useEffect, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Bell,
  Download,
  Eye,
  EyeOff,
  Globe,
  KeyRound,
  Lock,
  MonitorSmartphone,
  ShieldCheck,
  Sliders,
  Trash2,
  User as UserIcon,
} from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { useAuth } from '../../context/AuthContext';
import { formatEventDate } from '../../lib/format';
import type { AccountSettings, ActiveSession, ApiResponse, TwoFactorSetup } from '../../types/api';
import { ErrorState, LoadingState } from '../../components/ui/Feedback';
import { ImageUploadField } from '../../components/ui/ImageUploadField';

export function AccountSettingsPage() {
  const { refreshProfile } = useAuth();
  const queryClient = useQueryClient();

  const [form, setForm] = useState<AccountSettings | null>(null);
  const [saveMsg, setSaveMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [showCurrentPw, setShowCurrentPw] = useState(false);
  const [showNewPw, setShowNewPw] = useState(false);

  const [totpSetup, setTotpSetup] = useState<TwoFactorSetup | null>(null);
  const [totpCode, setTotpCode] = useState('');
  const [disablePw, setDisablePw] = useState('');
  const [showDisablePw, setShowDisablePw] = useState(false);

  const settingsQuery = useQuery({
    queryKey: ['account', 'settings'],
    queryFn: async () => (await apiClient.get<ApiResponse<AccountSettings>>('/account/settings')).data.data,
  });

  const sessionsQuery = useQuery({
    queryKey: ['account', 'sessions'],
    queryFn: async () => (await apiClient.get<ApiResponse<ActiveSession[]>>('/account/sessions')).data.data,
  });

  useEffect(() => {
    if (settingsQuery.data) {
      setForm(settingsQuery.data);
    }
  }, [settingsQuery.data]);

  const saveSettingsMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setSaveMsg(null);
      if (!form) return;
      const res = await apiClient.put<ApiResponse<AccountSettings>>('/account/settings', form);
      setForm(res.data.data);
      await refreshProfile();
    },
    onSuccess: () => {
      setSaveMsg({ ok: true, text: 'All account settings saved.' });
      void queryClient.invalidateQueries({ queryKey: ['account', 'settings'] });
    },
    onError: (err) => setSaveMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const passwordMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setSaveMsg(null);
      await apiClient.post('/users/me/change-password', { currentPassword, newPassword });
    },
    onSuccess: () => {
      setCurrentPassword('');
      setNewPassword('');
      setSaveMsg({ ok: true, text: 'Password changed and other sessions revoked.' });
      void queryClient.invalidateQueries({ queryKey: ['account', 'sessions'] });
    },
    onError: (err) => setSaveMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const enableEmail2faMutation = useMutation({
    mutationFn: async () => {
      setSaveMsg(null);
      const res = await apiClient.post<ApiResponse<AccountSettings>>('/account/2fa/enable', { method: 'EMAIL_OTP' });
      return res.data.data;
    },
    onSuccess: (updated) => {
      setForm(updated);
      setTotpSetup(null);
      setSaveMsg({ ok: true, text: 'Two-Factor Authentication (Email OTP) enabled.' });
    },
    onError: (err) => setSaveMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const setupTotpMutation = useMutation({
    mutationFn: async () => (await apiClient.post<ApiResponse<TwoFactorSetup>>('/account/2fa/totp-setup')).data.data,
    onSuccess: (data) => setTotpSetup(data),
    onError: (err) => setSaveMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const enableTotpMutation = useMutation({
    mutationFn: async () => {
      setSaveMsg(null);
      const res = await apiClient.post<ApiResponse<AccountSettings>>('/account/2fa/enable', {
        method: 'TOTP',
        code: totpCode,
      });
      return res.data.data;
    },
    onSuccess: (updated) => {
      setForm(updated);
      setTotpSetup(null);
      setTotpCode('');
      setSaveMsg({ ok: true, text: 'Authenticator App (TOTP) 2FA enabled.' });
    },
    onError: (err) => setSaveMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const disable2faMutation = useMutation({
    mutationFn: async (e: FormEvent) => {
      e.preventDefault();
      setSaveMsg(null);
      const res = await apiClient.post<ApiResponse<AccountSettings>>('/account/2fa/disable', {
        currentPassword: disablePw,
      });
      return res.data.data;
    },
    onSuccess: (updated) => {
      setForm(updated);
      setDisablePw('');
      setSaveMsg({ ok: true, text: 'Two-Factor Authentication turned off.' });
    },
    onError: (err) => setSaveMsg({ ok: false, text: getApiErrorMessage(err) }),
  });

  const revokeSessionMutation = useMutation({
    mutationFn: async (sessionId: string) => {
      await apiClient.delete(`/account/sessions/${sessionId}`);
    },
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['account', 'sessions'] }),
  });

  const handleExportPersonalData = async () => {
    try {
      const res = await apiClient.get<ApiResponse<Record<string, unknown>>>('/account/export-data');
      const blob = new Blob([JSON.stringify(res.data.data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'eventsphere-account-export.json';
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setSaveMsg({ ok: false, text: getApiErrorMessage(err) });
    }
  };

  if (settingsQuery.isLoading || !form) return <LoadingState label="Loading account settings..." />;
  if (settingsQuery.isError) return <ErrorState message={getApiErrorMessage(settingsQuery.error)} />;

  const toggle = (key: keyof AccountSettings) => {
    setForm((prev) => (prev ? { ...prev, [key]: !prev[key] } : prev));
  };

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Account Settings &amp; Security</h1>
          <p className="text-sm text-slate-600">
            Manage your identity, localization, notifications, privacy, Two-Factor Authentication, and active sessions.
          </p>
        </div>
        <button
          type="button"
          onClick={() => void handleExportPersonalData()}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          <Download className="h-4 w-4" /> Export My Data (JSON)
        </button>
      </div>

      {saveMsg && (
        <div
          className={`rounded-xl border p-3.5 text-sm ${
            saveMsg.ok
              ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
              : 'border-rose-200 bg-rose-50 text-rose-700'
          }`}
        >
          {saveMsg.text}
        </div>
      )}

      {/* 1. PROFILE, LOCALIZATION, NOTIFICATION, PRIVACY & PREFERENCES (24+ SETTINGS) */}
      <form onSubmit={(e) => saveSettingsMutation.mutate(e)} className="space-y-8">
        <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <UserIcon className="h-4 w-4 text-indigo-600" /> 1. Identity &amp; Profile Details
          </h2>
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-semibold text-slate-600">1. Full Name</label>
              <input required value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">2. Phone Number</label>
              <input value={form.phone || ''} onChange={(e) => setForm({ ...form, phone: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">3. Job Title / Role Label</label>
              <input value={form.jobTitle || ''} onChange={(e) => setForm({ ...form, jobTitle: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">4. Company / Organization</label>
              <input value={form.companyName || ''} onChange={(e) => setForm({ ...form, companyName: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">5. City</label>
              <input value={form.city || ''} onChange={(e) => setForm({ ...form, city: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">6. Country</label>
              <input value={form.country || ''} onChange={(e) => setForm({ ...form, country: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">7. Website URL</label>
              <input value={form.websiteUrl || ''} onChange={(e) => setForm({ ...form, websiteUrl: e.target.value })} placeholder="https://..." className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">8. Bio / About</label>
              <input value={form.bio || ''} onChange={(e) => setForm({ ...form, bio: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div className="sm:col-span-2">
              <ImageUploadField label="9. Avatar / Profile Image" value={form.avatarUrl || ''} onChange={(url) => setForm({ ...form, avatarUrl: url })} />
            </div>
          </div>

          {form.role === 'ORGANIZER' && (
            <div className="mt-4 grid gap-4 rounded-xl border border-indigo-100 bg-indigo-50/40 p-4 sm:grid-cols-2">
              <div>
                <label className="block text-xs font-semibold text-slate-700">Organization Display Name</label>
                <input value={form.organizationName || ''} onChange={(e) => setForm({ ...form, organizationName: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm" />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700">Organization Contact Email</label>
                <input value={form.organizationContactEmail || ''} onChange={(e) => setForm({ ...form, organizationContactEmail: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm" />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700">Organization Contact Phone</label>
                <input value={form.organizationContactPhone || ''} onChange={(e) => setForm({ ...form, organizationContactPhone: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm" />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700">Organization Public Bio</label>
                <input value={form.organizationBio || ''} onChange={(e) => setForm({ ...form, organizationBio: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm" />
              </div>
            </div>
          )}
        </section>

        <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <Globe className="h-4 w-4 text-indigo-600" /> 2. Localization, Display &amp; Billing Preferences
          </h2>
          <div className="grid gap-4 sm:grid-cols-3">
            <div>
              <label className="block text-xs font-semibold text-slate-600">10. Language</label>
              <select value={form.preferredLanguage} onChange={(e) => setForm({ ...form, preferredLanguage: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                <option value="en">English (en)</option>
                <option value="am">Amharic (am)</option>
                <option value="om">Afaan Oromo (om)</option>
                <option value="fr">French (fr)</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">11. Preferred Timezone</label>
              <select value={form.preferredTimezone} onChange={(e) => setForm({ ...form, preferredTimezone: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                <option value="Africa/Addis_Ababa">Africa/Addis_Ababa</option>
                <option value="UTC">UTC</option>
                <option value="America/New_York">America/New_York</option>
                <option value="Europe/London">Europe/London</option>
                <option value="Asia/Dubai">Asia/Dubai</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">12. Preferred Currency</label>
              <select value={form.preferredCurrency} onChange={(e) => setForm({ ...form, preferredCurrency: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                <option value="ETB">ETB</option>
                <option value="USD">USD</option>
                <option value="EUR">EUR</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">13. Date Format</label>
              <select value={form.dateFormat} onChange={(e) => setForm({ ...form, dateFormat: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                <option value="MMM d, yyyy">Dec 16, 2026</option>
                <option value="dd/MM/yyyy">16/12/2026</option>
                <option value="yyyy-MM-dd">2026-12-16</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">14. Theme Mode</label>
              <select value={form.themePreference} onChange={(e) => setForm({ ...form, themePreference: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                <option value="light">Light</option>
                <option value="dark">Dark</option>
                <option value="system">System Default</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">15. Ticket Delivery Format</label>
              <select value={form.ticketDeliveryFormat} onChange={(e) => setForm({ ...form, ticketDeliveryFormat: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                <option value="QR_AND_PDF">QR Pass + Email Summary</option>
                <option value="QR_ONLY">QR Pass Only</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">16. Reminder Lead Time (Hours)</label>
              <input type="number" min={1} max={168} value={form.reminderHoursBefore} onChange={(e) => setForm({ ...form, reminderHoursBefore: Number(e.target.value) })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">17. Receipt Company Name</label>
              <input value={form.receiptCompanyName || ''} onChange={(e) => setForm({ ...form, receiptCompanyName: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600">18. Receipt Tax / TIN ID</label>
              <input value={form.receiptTaxId || ''} onChange={(e) => setForm({ ...form, receiptTaxId: e.target.value })} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
          </div>
        </section>

        <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <Bell className="h-4 w-4 text-indigo-600" /> 3. Notifications, Security Alerts &amp; Privacy Toggles
          </h2>
          <div className="grid gap-3 sm:grid-cols-2">
            {(
              [
                ['compactUi', '19. Compact Dashboard Density'],
                ['notifyOnLogin', '20. Email Alert on New Account Sign-In'],
                ['securityAlertsEnabled', '21. Security & Password Change Alerts'],
                ['emailNotificationsEnabled', '22. Master Email Notifications'],
                ['inAppNotificationsEnabled', '23. In-App Notification Center Alerts'],
                ['bookingEmailsEnabled', '24. Booking & Ticket Receipt Emails'],
                ['reminderEmailsEnabled', '25. Upcoming Event Reminder Emails'],
                ['marketingEmailsEnabled', '26. Featured Events & Promo Digests'],
                ['weeklyDigestEnabled', '27. Weekly Platform Activity Digest'],
                ['profileVisibleToPublic', '28. Public Profile Visibility'],
                ['showAttendancePublicly', '29. Show Public Attendance / Review Badges'],
                ['autoAddToCalendar', '30. Auto-Prompt Calendar (.ics) on Booking'],
              ] as [keyof AccountSettings, string][]
            ).map(([key, label]) => (
              <label key={key} className="flex cursor-pointer items-center justify-between rounded-xl border border-slate-200 p-3 text-sm hover:bg-slate-50">
                <span className="font-medium text-slate-700">{label}</span>
                <input
                  type="checkbox"
                  checked={Boolean(form[key])}
                  onChange={() => toggle(key)}
                  className="h-4 w-4 accent-indigo-600"
                />
              </label>
            ))}
          </div>
        </section>

        <button
          type="submit"
          disabled={saveSettingsMutation.isPending}
          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-6 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          <Sliders className="h-4 w-4" />
          {saveSettingsMutation.isPending ? 'Saving All Settings...' : 'Save All Account Settings'}
        </button>
      </form>

      {/* 2FA TOGGLE (ON / OFF) */}
      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
              <ShieldCheck className="h-5 w-5 text-indigo-600" /> Two-Factor Authentication (2FA)
            </h2>
            <p className="text-xs text-slate-600">
              Protect your account with a 6-digit verification code on login (Email OTP or Authenticator App TOTP).
            </p>
          </div>
          <span
            className={`rounded-full px-3 py-1 text-xs font-bold ${
              form.twoFactorEnabled ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-100 text-slate-700'
            }`}
          >
            {form.twoFactorEnabled ? `ENABLED (${form.twoFactorMethod})` : 'DISABLED'}
          </span>
        </div>

        {form.twoFactorEnabled ? (
          <form onSubmit={(e) => disable2faMutation.mutate(e)} className="flex flex-wrap items-end gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
            <div className="min-w-60 flex-1">
              <label className="block text-xs font-semibold text-slate-700">Confirm Password to Turn Off 2FA</label>
              <div className="relative mt-1">
                <input
                  type={showDisablePw ? 'text' : 'password'}
                  required
                  value={disablePw}
                  onChange={(e) => setDisablePw(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-3 pr-9 text-sm"
                />
                <button
                  type="button"
                  onClick={() => setShowDisablePw((v) => !v)}
                  className="absolute inset-y-0 right-0 flex items-center px-2.5 text-slate-400"
                >
                  {showDisablePw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>
            <button
              type="submit"
              disabled={disable2faMutation.isPending}
              className="rounded-xl border border-rose-300 bg-white px-4 py-2 text-sm font-semibold text-rose-700 hover:bg-rose-50"
            >
              Turn Off 2FA
            </button>
          </form>
        ) : (
          <div className="space-y-4">
            <div className="flex flex-wrap gap-3">
              <button
                type="button"
                disabled={enableEmail2faMutation.isPending}
                onClick={() => enableEmail2faMutation.mutate()}
                className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                Turn On Email OTP 2FA
              </button>
              <button
                type="button"
                disabled={setupTotpMutation.isPending}
                onClick={() => setupTotpMutation.mutate()}
                className="rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2 text-sm font-semibold text-indigo-700 hover:bg-indigo-100"
              >
                Setup Authenticator App (TOTP)
              </button>
            </div>

            {totpSetup && (
              <div className="space-y-3 rounded-xl border border-indigo-200 bg-indigo-50/40 p-4 text-xs">
                <p className="font-semibold text-slate-900">
                  Add this secret key to Google Authenticator / Authy:
                </p>
                <p className="break-all rounded bg-white p-2 font-mono font-bold text-indigo-700">{totpSetup.secret}</p>
                <div className="flex flex-wrap items-center gap-2">
                  <input
                    value={totpCode}
                    onChange={(e) => setTotpCode(e.target.value)}
                    maxLength={6}
                    placeholder="Enter 6-digit code"
                    className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-mono text-sm"
                  />
                  <button
                    type="button"
                    onClick={() => enableTotpMutation.mutate()}
                    className="rounded-lg bg-emerald-600 px-4 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                  >
                    Verify &amp; Enable TOTP
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </section>

      {/* CHANGE PASSWORD */}
      <form onSubmit={(e) => passwordMutation.mutate(e)} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <KeyRound className="h-4 w-4 text-indigo-600" /> Change Password
        </h2>
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="block text-xs font-semibold text-slate-600">Current Password</label>
            <div className="relative mt-1">
              <input
                type={showCurrentPw ? 'text' : 'password'}
                required
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                className="w-full rounded-lg border border-slate-300 py-2 pl-3 pr-9 text-sm"
              />
              <button
                type="button"
                onClick={() => setShowCurrentPw((v) => !v)}
                className="absolute inset-y-0 right-0 flex items-center px-2.5 text-slate-400"
              >
                {showCurrentPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-600">New Password (min 8 chars)</label>
            <div className="relative mt-1">
              <input
                type={showNewPw ? 'text' : 'password'}
                required
                minLength={8}
                maxLength={72}
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                className="w-full rounded-lg border border-slate-300 py-2 pl-3 pr-9 text-sm"
              />
              <button
                type="button"
                onClick={() => setShowNewPw((v) => !v)}
                className="absolute inset-y-0 right-0 flex items-center px-2.5 text-slate-400"
              >
                {showNewPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
          </div>
        </div>
        <button type="submit" disabled={passwordMutation.isPending} className="inline-flex items-center gap-2 rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">
          <Lock className="h-4 w-4" /> Update Password
        </button>
      </form>

      {/* ACTIVE SESSIONS */}
      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
          <MonitorSmartphone className="h-4 w-4 text-indigo-600" /> Active Authenticated Sessions ({sessionsQuery.data?.length ?? 0})
        </h2>
        <div className="divide-y divide-slate-100 text-xs">
          {sessionsQuery.data?.map((s) => (
            <div key={s.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
              <div>
                <p className="font-semibold text-slate-900">{s.userAgent || 'Browser / API Client'}</p>
                <p className="text-slate-500">
                  IP: {s.ipAddress || '—'} · Signed in: {formatEventDate(s.createdAt)} · Expires: {formatEventDate(s.expiresAt)}
                </p>
              </div>
              <button
                type="button"
                onClick={() => revokeSessionMutation.mutate(s.id)}
                className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1 font-semibold text-rose-700 hover:bg-rose-50"
              >
                <Trash2 className="h-3.5 w-3.5" /> Revoke
              </button>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
