import { useState, type FormEvent } from 'react';
import { Mail, MapPin, Phone, Send } from 'lucide-react';

export function ContactPage() {
  const [submitted, setSubmitted] = useState(false);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    setSubmitted(true);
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
          {submitted ? (
            <div className="rounded-xl bg-emerald-50 p-6 text-center text-emerald-800">
              <p className="font-bold">Message received</p>
              <p className="mt-1 text-sm">Our operations team will respond to your inquiry shortly.</p>
            </div>
          ) : (
            <>
              <div>
                <label className="block text-sm font-medium text-slate-700">Your Name</label>
                <input required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">Email Address</label>
                <input type="email" required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">Message</label>
                <textarea rows={4} required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
              </div>
              <button
                type="submit"
                className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                <Send className="h-4 w-4" /> Send Message
              </button>
            </>
          )}
        </form>
      </div>
    </div>
  );
}
