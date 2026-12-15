import { ShieldCheck, Ticket, Users } from 'lucide-react';

export function AboutPage() {
  return (
    <div className="mx-auto max-w-4xl px-4 py-14 sm:px-6 lg:px-8">
      <h1 className="text-3xl font-extrabold tracking-tight text-slate-900">About EventSphere</h1>
      <p className="mt-4 text-base leading-relaxed text-slate-600">
        EventSphere is an end-to-end event discovery, booking, payment, and digital check-in platform built
        for organizers, attendees, and venue operations teams.
      </p>

      <div className="mt-10 grid gap-6 sm:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white p-6">
          <Ticket className="h-6 w-6 text-indigo-600" />
          <h2 className="mt-3 font-bold text-slate-900">Concurrency-Safe Ticketing</h2>
          <p className="mt-1 text-sm text-slate-600">
            Transactional reservations and idempotent checkouts protect ticket inventory under load.
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-6">
          <ShieldCheck className="h-6 w-6 text-indigo-600" />
          <h2 className="mt-3 font-bold text-slate-900">Cryptographic Check-In</h2>
          <p className="mt-1 text-sm text-slate-600">
            HMAC-signed QR passes with atomic single-use gate verification stop duplication and reuse.
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-6">
          <Users className="h-6 w-6 text-indigo-600" />
          <h2 className="mt-3 font-bold text-slate-900">Role-Based Portals</h2>
          <p className="mt-1 text-sm text-slate-600">
            Dedicated workflows for Attendees, Organizers, Event Staff, and Super Administrators.
          </p>
        </div>
      </div>
    </div>
  );
}
