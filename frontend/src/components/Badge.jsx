const STYLES = {
  BOOKED: 'bg-sky-50 text-sky-700 border-sky-200',
  MATCHED: 'bg-indigo-50 text-indigo-700 border-indigo-200',
  SETTLED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  FAILED: 'bg-rose-50 text-rose-700 border-rose-200',
  CANCELLED: 'bg-slate-100 text-slate-600 border-slate-200',
  BUY: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  SELL: 'bg-amber-50 text-amber-800 border-amber-200',
  OPEN: 'bg-rose-50 text-rose-700 border-rose-200',
  INVESTIGATING: 'bg-amber-50 text-amber-800 border-amber-200',
  RESOLVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  WAIVED: 'bg-slate-100 text-slate-600 border-slate-200',
  MISSING_INTERNAL: 'bg-rose-50 text-rose-700 border-rose-200',
  MISSING_BROKER: 'bg-orange-50 text-orange-700 border-orange-200',
  QUANTITY_MISMATCH: 'bg-amber-50 text-amber-800 border-amber-200',
  PRICE_MISMATCH: 'bg-purple-50 text-purple-700 border-purple-200',
  TRADE_MISMATCH: 'bg-fuchsia-50 text-fuchsia-700 border-fuchsia-200',
  HIGH: 'bg-rose-50 text-rose-700 border-rose-200',
  MEDIUM: 'bg-amber-50 text-amber-800 border-amber-200',
  LOW: 'bg-slate-100 text-slate-600 border-slate-200',
  TRADE_SETTLEMENT: 'bg-slate-100 text-slate-700 border-slate-200',
  DIVIDEND: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  STOCK_SPLIT: 'bg-indigo-50 text-indigo-700 border-indigo-200',
  BONUS_ISSUE: 'bg-sky-50 text-sky-700 border-sky-200',
  ANNOUNCED: 'bg-sky-50 text-sky-700 border-sky-200',
  APPLIED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  REVERSED: 'bg-amber-50 text-amber-800 border-amber-200',
  FRACTIONAL_CASH: 'bg-teal-50 text-teal-700 border-teal-200',
  CA_REVERSAL: 'bg-rose-50 text-rose-700 border-rose-200',
  APPLY: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  REVERSAL: 'bg-rose-50 text-rose-700 border-rose-200',
};

export function Badge({ value }) {
  const cls = STYLES[value] || 'bg-slate-100 text-slate-700 border-slate-200';
  return (
    <span className={`inline-flex items-center rounded-md border px-2 py-0.5 text-[11px] font-semibold tracking-wide ${cls}`}>
      {String(value || '').replace(/_/g, ' ')}
    </span>
  );
}

export function fmtMoney(val, currency = 'USD') {
  const num = Number(val ?? 0);
  const formatted = new Intl.NumberFormat('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(Math.abs(num));
  const sign = num < 0 ? '-' : '';
  return `${sign}${currency === 'USD' ? '$' : currency + ' '}${formatted}`;
}

export function fmtNum(val, maxDec = 4) {
  if (val === null || val === undefined) return '—';
  const num = Number(val);
  return new Intl.NumberFormat('en-US', {
    minimumFractionDigits: 0,
    maximumFractionDigits: maxDec,
  }).format(num);
}

export function fmtPrice(val) {
  if (val === null || val === undefined) return '—';
  const num = Number(val);
  return new Intl.NumberFormat('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 6,
  }).format(num);
}
