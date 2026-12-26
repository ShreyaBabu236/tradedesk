import { ArrowRight, AlertTriangle, CheckCircle2, Clock, Layers, TrendingUp, Wallet } from 'lucide-react';
import { Badge, fmtMoney, fmtNum, fmtPrice } from './Badge.jsx';

export function DashboardView({ dashboard, onNavigate }) {
  if (!dashboard) return null;

  const cards = [
    { label: 'Total Trades', value: dashboard.totalTrades, icon: Layers, tone: 'text-slate-700 bg-slate-100' },
    { label: 'Open / Pending', value: dashboard.openTrades, icon: Clock, tone: 'text-sky-700 bg-sky-50' },
    { label: 'Settled Trades', value: dashboard.settledTrades, icon: CheckCircle2, tone: 'text-emerald-700 bg-emerald-50' },
    { label: 'Open Breaks', value: dashboard.openBreaks, icon: AlertTriangle, tone: dashboard.openBreaks > 0 ? 'text-rose-700 bg-rose-50' : 'text-slate-500 bg-slate-100' },
    { label: 'Settled Market Value', value: fmtMoney(dashboard.totalMarketValue), icon: TrendingUp, tone: 'text-indigo-700 bg-indigo-50', mono: true },
    { label: 'Net Trade Cash', value: fmtMoney(dashboard.totalNetCash), icon: Wallet, tone: 'text-slate-700 bg-slate-100', mono: true },
  ];

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
        {cards.map((c) => {
          const Icon = c.icon;
          return (
            <div key={c.label} className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-xs font-medium uppercase tracking-wider text-slate-500">{c.label}</p>
                  <p className={`mt-2 text-2xl font-semibold text-slate-900 ${c.mono ? 'num' : ''}`}>{c.value}</p>
                </div>
                <div className={`rounded-lg p-2.5 ${c.tone}`}>
                  <Icon className="h-5 w-5" />
                </div>
              </div>
            </div>
          );
        })}
      </div>

      <div className="grid grid-cols-1 gap-6 xl:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white shadow-xs xl:col-span-2">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
            <h2 className="text-sm font-semibold text-slate-900">Recent Trades</h2>
            <button
              onClick={() => onNavigate('trades')}
              className="inline-flex items-center gap-1 text-xs font-medium text-indigo-600 hover:text-indigo-700"
            >
              Open Blotter <ArrowRight className="h-3.5 w-3.5" />
            </button>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 text-[11px] uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-2.5 font-semibold">Ref</th>
                  <th className="px-4 py-2.5 font-semibold">Account</th>
                  <th className="px-4 py-2.5 font-semibold">Symbol</th>
                  <th className="px-4 py-2.5 font-semibold">Side</th>
                  <th className="px-4 py-2.5 text-right font-semibold">Qty</th>
                  <th className="px-4 py-2.5 text-right font-semibold">Price</th>
                  <th className="px-4 py-2.5 font-semibold">Settle</th>
                  <th className="px-4 py-2.5 font-semibold">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {dashboard.recentTrades.length === 0 ? (
                  <tr>
                    <td colSpan={8} className="px-4 py-8 text-center text-xs text-slate-500">
                      No trades booked yet.
                    </td>
                  </tr>
                ) : (
                  dashboard.recentTrades.map((t) => (
                    <tr key={t.id} className="hover:bg-slate-50/70">
                      <td className="num px-4 py-2.5 text-xs font-medium text-slate-900">{t.tradeRef}</td>
                      <td className="num px-4 py-2.5 text-xs text-slate-600">{t.accountCode}</td>
                      <td className="num px-4 py-2.5 text-xs font-semibold text-slate-900">{t.symbol}</td>
                      <td className="px-4 py-2.5"><Badge value={t.side} /></td>
                      <td className="num px-4 py-2.5 text-right text-xs text-slate-700">{fmtNum(t.quantity)}</td>
                      <td className="num px-4 py-2.5 text-right text-xs text-slate-700">{fmtPrice(t.price)}</td>
                      <td className="num px-4 py-2.5 text-xs text-slate-600">{t.settlementDate}</td>
                      <td className="px-4 py-2.5"><Badge value={t.status} /></td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>

        <div className="space-y-6">
          <div className="rounded-xl border border-slate-200 bg-white shadow-xs">
            <div className="border-b border-slate-200 px-5 py-3.5">
              <h2 className="text-sm font-semibold text-slate-900">Accounts (Derived Trade Cash)</h2>
            </div>
            <div className="divide-y divide-slate-100">
              {dashboard.accounts.map((a) => (
                <div key={a.id} className="flex items-center justify-between px-5 py-3">
                  <div>
                    <p className="text-sm font-medium text-slate-900">{a.accountName}</p>
                    <p className="num text-xs text-slate-500">{a.accountCode} · {a.accountType}</p>
                  </div>
                  <p className={`num text-sm font-semibold ${Number(a.cashBalance) < 0 ? 'text-rose-700' : 'text-emerald-700'}`}>
                    {fmtMoney(a.cashBalance, a.currency)}
                  </p>
                </div>
              ))}
            </div>
          </div>

          <div className="rounded-xl border border-slate-200 bg-white shadow-xs">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
              <h2 className="text-sm font-semibold text-slate-900">Active Recon Breaks</h2>
              <button
                onClick={() => onNavigate('breaks')}
                className="inline-flex items-center gap-1 text-xs font-medium text-indigo-600 hover:text-indigo-700"
              >
                Reconcile <ArrowRight className="h-3.5 w-3.5" />
              </button>
            </div>
            {dashboard.activeBreaks.length === 0 ? (
              <p className="px-5 py-6 text-center text-xs text-slate-500">
                No active breaks. Upload a broker CSV on the Breaks tab to reconcile.
              </p>
            ) : (
              <div className="divide-y divide-slate-100">
                {dashboard.activeBreaks.map((b) => (
                  <div key={b.id} className="px-5 py-3">
                    <div className="flex items-center justify-between">
                      <span className="num text-xs font-semibold text-slate-900">{b.tradeRef || b.breakRef}</span>
                      <Badge value={b.breakType} />
                    </div>
                    <p className="mt-1 text-xs text-slate-500 line-clamp-2">{b.description}</p>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
