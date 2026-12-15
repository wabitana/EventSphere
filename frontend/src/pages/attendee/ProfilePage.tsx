import { useState, type FormEvent } from 'react';
import { Save, Shield } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { StatusBadge } from '../../components/ui/Feedback';

export function ProfilePage() {
  const { user, refreshProfile } = useAuth();
  const [fullName, setFullName] = useState(user?.fullName || '');
  const [phone, setPhone] = useState(user?.phone || '');
  const [profileMsg, setProfileMsg] = useState<string | null>(null);
  const [profileErr, setProfileErr] = useState<string | null>(null);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [pwMsg, setPwMsg] = useState<string | null>(null);
  const [pwErr, setPwErr] = useState<string | null>(null);

  const handleProfileSave = async (e: FormEvent) => {
    e.preventDefault();
    setProfileMsg(null);
    setProfileErr(null);
    try {
      await apiClient.put('/users/me', { fullName, phone });
      await refreshProfile();
      setProfileMsg('Profile updated.');
    } catch (err) {
      setProfileErr(getApiErrorMessage(err));
    }
  };

  const handlePasswordChange = async (e: FormEvent) => {
    e.preventDefault();
    setPwMsg(null);
    setPwErr(null);
    try {
      await apiClient.post('/users/me/change-password', { currentPassword, newPassword });
      setCurrentPassword('');
      setNewPassword('');
      setPwMsg('Password changed and active sessions rotated.');
    } catch (err) {
      setPwErr(getApiErrorMessage(err));
    }
  };

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Account Profile</h1>
        <p className="text-sm text-slate-600">Manage your personal details and security credentials.</p>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <form onSubmit={handleProfileSave} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-bold text-slate-900">Profile Details</h2>
            {user && <StatusBadge status={user.status} />}
          </div>
          {profileMsg && <p className="rounded-lg bg-emerald-50 p-2.5 text-xs text-emerald-700">{profileMsg}</p>}
          {profileErr && <p className="rounded-lg bg-rose-50 p-2.5 text-xs text-rose-700">{profileErr}</p>}

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wider text-slate-500">Email</label>
            <input disabled value={user?.email || ''} className="mt-1 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-500" />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">Full Name</label>
            <input required value={fullName} onChange={(e) => setFullName(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">Phone</label>
            <input value={phone} onChange={(e) => setPhone(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <button type="submit" className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700">
            <Save className="h-4 w-4" /> Save Changes
          </button>
        </form>

        <form onSubmit={handlePasswordChange} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <Shield className="h-4 w-4 text-indigo-600" /> Change Password
          </h2>
          {pwMsg && <p className="rounded-lg bg-emerald-50 p-2.5 text-xs text-emerald-700">{pwMsg}</p>}
          {pwErr && <p className="rounded-lg bg-rose-50 p-2.5 text-xs text-rose-700">{pwErr}</p>}

          <div>
            <label className="block text-sm font-medium text-slate-700">Current Password</label>
            <input type="password" required value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">New Password</label>
            <input type="password" required minLength={8} maxLength={72} value={newPassword} onChange={(e) => setNewPassword(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>

          <button type="submit" className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-800 hover:bg-slate-50">
            Update Password
          </button>
        </form>
      </div>
    </div>
  );
}
