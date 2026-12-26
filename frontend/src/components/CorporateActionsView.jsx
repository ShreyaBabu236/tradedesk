import { Database, GitCommitHorizontal } from 'lucide-react';

export function CorporateActionsView() {
  const rules = [
    'Supported types: DIVIDEND, STOCK_SPLIT, and BONUS_ISSUE (no coupons).',
    'Record-date eligibility computed strictly from settled trade history (plus prior non-reversed corporate action deltas), never from current settled_qty.',
    'Splits and bonuses round the new total shares down first, then subtract eligible qty (e.g., 5 shares in a 1-for-2 reverse split = 2 shares + 0.5 cash). Fraction is never negative.',
    'cash_in_lieu_price is explicitly required whenever any account has a fractional share (never defaults to last_price).',
    'Database unique constraint UNIQUE (corporate_action_id, account_id, entry_kind) prevents applying or reversing an action twice per account.',
    'Reversal uses offsetting ledger/application entries and is blocked if later trades or corporate actions exist on that holding.',
  ];

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
      <div className="flex items-start gap-3">
        <div className="rounded-lg bg-indigo-50 p-2.5 text-indigo-700">
          <GitCommitHorizontal className="h-5 w-5" />
        </div>
        <div>
          <h2 className="text-base font-semibold text-slate-900">Corporate Actions — Schema Ready (Next Phase)</h2>
          <p className="mt-1 text-sm text-slate-600">
            This milestone builds trade processing and broker CSV reconciliation only. The PostgreSQL-mode schema tables (<span className="num font-medium">corporate_actions</span> and <span className="num font-medium">corporate_action_applications</span>) are created and constraint-tested, ready for preview, apply, and reversal workflows next.
          </p>
        </div>
      </div>

      <div className="mt-5 rounded-lg border border-slate-200 bg-slate-50 p-4">
        <div className="mb-2 flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-600">
          <Database className="h-3.5 w-3.5" /> Enforced Design Rules
        </div>
        <ul className="space-y-1.5 text-xs text-slate-700 list-disc pl-5">
          {rules.map((r) => (
            <li key={r}>{r}</li>
          ))}
        </ul>
      </div>
    </div>
  );
}
