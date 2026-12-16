import { useState, type FormEvent } from 'react';
import { CheckCircle2, Mail, MapPin, Phone, Send } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { useAuth } from '../../context/AuthContext';
import type { ApiResponse, ContactMessage } from '../../types/api';

export function ContactPage() {
  const { user } = useAuth();
  const [name, setName] = useState(user?.fullName || '');
  const [email, setEmail] = useState(user?.email || '');
  const [subject, setSubject] = useState('');
  const [category, setCategory] = useState('GENERAL');
  const [message, setMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [createdTicket, setCreatedTicket] = useState<ContactMessage | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSubmitting(true);
    try {
      const res = await apiClient.post<ApiResponse<ContactMessage>>('/contact', {
        name,
        email,
        subject,
        category,
        message,
      });
      setCreatedTicket(res.data.data);
      setSubject('');
      setMessage('');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-5xl px-4 py-14 sm:px-6 lg:px-8">
      <h1 className="text-3xl font-extrabold tracking-tight text-slate-900">Contact Support</h1>
      <p className="mt-2 text-sm text-slate-600">
        Need help with ticket bookings, organizer onboarding, or event check-in equipment? Reach out below.
      </p>

      <div className="mt-8 grid gap-8 md:grid-cols-5">
        <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 md:col-span-2">
          <div className="flex items-start gap-3">
            <Mail className="mt-0.5 h-5 w-5 text-indigo-600" />
            <div>
              <p className="text-sm font-bold text-slate-900">Email</p>
              <p className="text-sm text-slate-600">support@eventsphere.example.com</p>
            </div>
          </div>
          <div className="flex items-start gap-3">
            <Phone className="mt-0.5 h-5 w-5 text-indigo-600" />
            <div>
              <p className="text-sm font-bold text-slate-900">Phone</p>
              <p className="text-sm text-slate-600">+251 11 000 0000</p>
            </div>
          </div>
          <div className="flex items-start gap-3">
            <MapPin className="mt-0.5 h-5 w-5 text-indigo-600" />
            <div>
              <p className="text-sm font-bold text-slate-900">Office</p>
              <p className="text-sm text-slate-600">Bole, Addis Ababa, Ethiopia</p>
            </div>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 md:col-span-3">
          {createdTicket ? (
            <div className="space-y-3 rounded-xl bg-emerald-50 p-6 text-center text-emerald-900">
              <CheckCircle2 className="mx-auto h-9 w-9 text-emerald-600" />
              <p className="text-base font-bold">Inquiry Submitted &amp; Emailed</p>
              <p className="text-xs font-mono text-emerald-700">Ticket ID: {createdTicket.id}</p>
              <p className="text-sm">Our support team has received your inquiry and will reply via email shortly.</p>
              <button
                type="button"
                onClick={() => setCreatedTicket(null)}
                className="rounded-lg border border-emerald-300 bg-white px-4 py-1.5 text-xs font-semibold text-emerald-800"
              >
                Send Another Inquiry
              </button>
            </div>
          ) : (
            <>
              {errorMsg && <div className="rounded-lg bg-rose-50 p-3 text-sm text-rose-700">{errorMsg}</div>}
              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="block text-sm font-medium text-slate-700">Your Name</label>
                  <input required value={name} onChange={(e) => setName(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Email Address</label>
                  <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
                </div>
              </div>
              <div className="grid gap-3 sm:grid-cols-3">
                <div className="sm:col-span-2">
                  <label className="block text-sm font-medium text-slate-700">Subject</label>
                  <input required value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="Brief summary" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Category</label>
                  <select value={category} onChange={(e) => setCategory(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm">
                    <option value="GENERAL">General</option>
                    <option value="BOOKING">Tickets &amp; Booking</option>
                    <option value="ORGANIZER">Organizer Onboarding</option>
                    <option value="PAYMENT">Payments &amp; Refunds</option>
                    <option value="TECHNICAL">QR &amp; Technical</option>
                  </select>
                </div>
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">Message</label>
                <textarea rows={4} required value={message} onChange={(e) => setMessage(e.target.value)} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
              </div>
              <button
                type="submit"
                disabled={submitting}
                className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                <Send className="h-4 w-4" /> {submitting ? 'Sending...' : 'Send Message'}
              </button>
            </>
          )}
        </form>
      </div>
    </div>
  );
}
