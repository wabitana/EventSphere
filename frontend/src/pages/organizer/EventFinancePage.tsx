import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, DollarSign, PlusCircle, Trash2, TrendingUp } from 'lucide-react';
import { apiClient, getApiErrorMessage } from '../../lib/apiClient';
import { formatCurrency, formatEventDate } from '../../lib/format';
import type { ApiResponse, EventBudgetSummary } from '../../types/api';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/Feedback';

const EXPENSE_CATEGORIES = [
  'Venue & Logistics',
  'Marketing & Ads',
  'Audio / Visual & Stage',
  'Catering & Hospitality',
  'Staffing & Security',
  'Speaker / Talent',
  'Permits & Insurance',
  'Other',
];

export function EventFinancePage() {
  const { eventId } = useParams<{ eventId: string }>();
  const queryClient = useQueryClient();
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState(EXPENSE_CATEGORIES[0]);
  const [amount, setAmount] = useState('');
  const [notes, setNotes] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);

  const summaryQuery = useQuery({
    queryKey: ['organizer', 'expenses', eventId],
    enabled: Boolean(eventId),
    queryFn: async () =>
      (await apiClient.get<ApiResponse<EventBudgetSummary>>(`/organizer/events/${eventId}/expenses`)).data.data,
  });

  const addMutation = useMutation({
    mutationFn: async () => {
      setFeedback(null);
      await apiClient.post(`/organizer/events/${eventId}/expenses`, {
        title: title.trim(),
        category,
        amount: Number(amount),
        notes: notes.trim() || null,
      });
    },
    onSuccess: () => {
      setTitle('');
      setAmount('');
      setNotes('');
      setFeedback('Expense recorded and net profit recalculated.');
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'expenses', eventId] });
    },
    onError: (err) => setFeedback(getApiErrorMessage(err)),
  });

  const deleteMutation = useMutation({
    mutationFn: async (expenseId: string) => {
      setFeedback(null);
      await apiClient.delete(`/organizer/events/${eventId}/expenses/${expenseId}`);
    },
    onSuccess: () => {
      setFeedback('Expense removed.');
      void queryClient.invalidateQueries({ queryKey: ['organizer', 'expenses', eventId] });
    },
    onError: (err) => setFeedback(getApiErrorMessage(err)),
  });

  const summary = summaryQuery.data;
  const categoryTotals = Object.entries(
    (summary?.expenses ?? []).reduce<Record<string, number>>((acc, exp) => {
      acc[exp.category] = (acc[exp.category] ?? 0) + exp.amount;
      return acc;
    }, {})
  ).sort((a, b) => b[1] - a[1]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <Link
            to="/organizer/events"
            className="mb-2 inline-flex items-center gap-1 text-xs font-semibold text-indigo-600 hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Manage Events
          </Link>
          <h1 className="text-2xl font-bold text-slate-900">Event Budget, Expenses &amp; Net Profit</h1>
          <p className="text-sm text-slate-600">
            Track production costs against live net ticket revenue to monitor event profitability.
          </p>
        </div>
      </div>

      {feedback && <p className="rounded-xl bg-slate-100 p-3 text-sm text-slate-800">{feedback}</p>}

      {summaryQuery.isLoading ? (
        <LoadingState label="Calculating event financials..." />
      ) : summaryQuery.isError ? (
        <ErrorState message={getApiErrorMessage(summaryQuery.error)} />
      ) : summary ? (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Net Ticket Revenue</p>
              <p className="mt-2 text-2xl font-extrabold text-slate-900">
                {formatCurrency(summary.netTicketRevenue, summary.currency)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Total Logged Expenses</p>
              <p className="mt-2 text-2xl font-extrabold text-rose-600">
                {formatCurrency(summary.totalExpenses, summary.currency)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5">
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Estimated Net Profit</p>
                <TrendingUp className="h-4 w-4 text-indigo-600" />
              </div>
              <p
                className={`mt-2 text-2xl font-extrabold ${
                  summary.netProfit >= 0 ? 'text-emerald-600' : 'text-rose-600'
                }`}
              >
                {formatCurrency(summary.netProfit, summary.currency)}
              </p>
            </div>
          </div>

          <div className="grid gap-6 lg:grid-cols-3">
            <form
              onSubmit={(e) => {
                e.preventDefault();
                addMutation.mutate();
              }}
              className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 lg:col-span-1"
            >
              <h2 className="inline-flex items-center gap-2 text-base font-bold text-slate-900">
                <PlusCircle className="h-4 w-4 text-indigo-600" /> Record Expense Item
              </h2>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-600">Expense Title</label>
                <input
                  type="text"
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Main stage lighting rental"
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-600">Category</label>
                <select
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                >
                  {EXPENSE_CATEGORIES.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-600">
                  Amount ({summary.currency})
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  required
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="250.00"
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-600">Notes (optional)</label>
                <textarea
                  rows={2}
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Vendor invoice reference..."
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <button
                type="submit"
                disabled={addMutation.isPending}
                className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
              >
                <DollarSign className="h-4 w-4" />
                {addMutation.isPending ? 'Saving...' : 'Add Expense'}
              </button>

              {categoryTotals.length > 0 && (
                <div className="space-y-2 border-t border-slate-100 pt-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Spend by Category
                  </p>
                  {categoryTotals.map(([cat, total]) => {
                    const pct = summary.totalExpenses > 0 ? Math.round((total / summary.totalExpenses) * 100) : 0;
                    return (
                      <div key={cat} className="space-y-1 text-xs">
                        <div className="flex justify-between">
                          <span className="font-medium text-slate-700">{cat}</span>
                          <span className="font-semibold text-slate-900">
                            {formatCurrency(total, summary.currency)} ({pct}%)
                          </span>
                        </div>
                        <div className="h-1.5 w-full overflow-hidden rounded-full bg-slate-100">
                          <div className="h-full bg-indigo-500" style={{ width: `${pct}%` }} />
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </form>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 lg:col-span-2">
              <h2 className="mb-4 text-base font-bold text-slate-900">Expense Ledger</h2>
              {summary.expenses.length === 0 ? (
                <EmptyState
                  title="No expenses recorded"
                  description="Add venue, marketing, catering, or staffing costs on the left to track event profit."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                    <thead className="bg-slate-50 text-xs font-semibold uppercase text-slate-500">
                      <tr>
                        <th className="px-3 py-2.5">Item</th>
                        <th className="px-3 py-2.5">Category</th>
                        <th className="px-3 py-2.5">Amount</th>
                        <th className="px-3 py-2.5">Recorded</th>
                        <th className="px-3 py-2.5 text-right">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {summary.expenses.map((exp) => (
                        <tr key={exp.id}>
                          <td className="px-3 py-3">
                            <p className="font-semibold text-slate-900">{exp.title}</p>
                            {exp.notes && <p className="text-xs text-slate-500">{exp.notes}</p>}
                          </td>
                          <td className="px-3 py-3 text-xs text-slate-600">{exp.category}</td>
                          <td className="px-3 py-3 font-semibold text-slate-900">
                            {formatCurrency(exp.amount, exp.currency)}
                          </td>
                          <td className="px-3 py-3 text-xs text-slate-500">{formatEventDate(exp.incurredAt)}</td>
                          <td className="px-3 py-3 text-right">
                            <button
                              type="button"
                              disabled={deleteMutation.isPending}
                              onClick={() => deleteMutation.mutate(exp.id)}
                              className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                            >
                              <Trash2 className="h-3.5 w-3.5" /> Remove
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
