import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { Badge, fmtMoney, fmtNum, fmtPrice } from './Badge.jsx';

export function HoldingsView({ accounts, securities, refreshKey, notify }) {
  const [holdings, setHoldings] = useState([]);
  const [ledger, setLedger] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [accountFilter, setAccountFilter] = useState('');
  const [symbolFilter, setSymbolFilter] = useState('');

  useEffect(() => {
    setLoading(true);
    setLoadError('');
    Promise.all([
      api.getHoldings({ accountCode: accountFilter, symbol: symbolFilter }),
      api.getCashLedger(accountFilter),
    ])
      .then(([h, l]) => {
        setHoldings(h);
        setLedger(l);
      })
      .catch((err) => {
        setLoadError(err.message);
        notify('error', err.message);
      })
      .finally(() => setLoading(false));
  }, [accountFilter, symbolFilter, refreshKey]);

  return (
    <div className="space-y-6">
      <div className="rounded-xl border border-slate-200 bg-white shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-5 py-3.5">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Positions &amp; Holdings ({holdings.length})</h2>
            <p className="text-xs text-slate-500">Seeded strictly from settled trades. Available-to-sell deducts open pending SELL orders.</p>
          </div>
          <div className="flex items-center gap-2">
            <select
              value={accountFilter}
              onChange={(e) => setAccountFilter(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-700"
            >
              <option value="">All Accounts</option>
              {accounts.map((a) => (
                <option key={a.accountCode} value={a.accountCode}>{a.accountCode}</option>
              ))}
            </select>
            <select
              value={symbolFilter}
              onChange={(e) => setSymbolFilter(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-700"
            >
              <option value="">All Symbols</option>
              {securities.map((s) => (
                <option key={s.symbol} value={s.symbol}>{s.symbol}</option>
              ))}
            </select>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-[11px] uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-4 py-2.5 font-semibold">Account</th>
                <th className="px-4 py-2.5 font-semibold">Symbol</th>
                <th className="px-4 py-2.5 text-right font-semibold">Settled Qty</th>
                <th className="px-4 py-2.5 text-right font-semibold">Pending Qty</th>
                <th className="px-4 py-2.5 text-right font-semibold">Pending Sell</th>
                <th className="px-4 py-2.5 text-right font-semibold">Avail. to Sell</th>
                <th className="px-4 py-2.5 text-right font-semibold">Avg Cost</th>
                <th className="px-4 py-2.5 text-right font-semibold">Last Price</th>
                <th className="px-4 py-2.5 text-right font-semibold">Market Value</th>
                <th className="px-4 py-2.5 text-right font-semibold">Unrealized P&amp;L</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-slate-500">Loading holdings…</td>
                </tr>
              ) : loadError ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-rose-700">{loadError}</td>
                </tr>
              ) : holdings.length === 0 ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-slate-500">No holdings found.</td>
                </tr>
              ) : (
                holdings.map((h) => (
                  <tr key={h.id} className="hover:bg-slate-50/70">
                    <td className="num px-4 py-2.5 text-slate-700">{h.accountCode}</td>
                    <td className="px-4 py-2.5">
                      <span className="num font-semibold text-slate-900">{h.symbol}</span>
                      <span className="ml-2 text-slate-400">{h.securityName}</span>
                    </td>
                    <td className="num px-4 py-2.5 text-right font-medium text-slate-900">{fmtNum(h.settledQty)}</td>
                    <td className={`num px-4 py-2.5 text-right ${Number(h.pendingQty) !== 0 ? 'font-medium text-indigo-700' : 'text-slate-500'}`}>
                      {fmtNum(h.pendingQty)}
                    </td>
                    <td className="num px-4 py-2.5 text-right text-amber-700">{fmtNum(h.openPendingSellQty)}</td>
                    <td className="num px-4 py-2.5 text-right font-semibold text-emerald-700">{fmtNum(h.availableToSellQty)}</td>
                    <td className="num px-4 py-2.5 text-right text-slate-700">{fmtPrice(h.avgCost)}</td>
                    <td className="num px-4 py-2.5 text-right text-slate-700">{fmtPrice(h.lastPrice)}</td>
                    <td className="num px-4 py-2.5 text-right font-medium text-slate-900">{fmtMoney(h.marketValue)}</td>
                    <td className={`num px-4 py-2.5 text-right font-semibold ${Number(h.unrealizedPnl) >= 0 ? 'text-emerald-700' : 'text-rose-700'}`}>
                      {fmtMoney(h.unrealizedPnl)}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Append-only Cash Ledger */}
      <div className="rounded-xl border border-slate-200 bg-white shadow-xs">
        <div className="border-b border-slate-200 px-5 py-3.5">
          <h2 className="text-sm font-semibold text-slate-900">Cash Ledger ({ledger.length})</h2>
          <p className="text-xs text-slate-500">Append-only ledger entries generated by trade settlements (no deposits, withdrawals, or coupons).</p>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-[11px] uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-4 py-2.5 font-semibold">Value Date</th>
                <th className="px-4 py-2.5 font-semibold">Account</th>
                <th className="px-4 py-2.5 font-semibold">Type</th>
                <th className="px-4 py-2.5 font-semibold">Description</th>
                <th className="px-4 py-2.5 text-right font-semibold">Amount</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">Loading cash ledger…</td>
                </tr>
              ) : loadError ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-rose-700">{loadError}</td>
                </tr>
              ) : ledger.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">No cash ledger entries found.</td>
                </tr>
              ) : (
                ledger.map((e) => (
                  <tr key={e.id} className="hover:bg-slate-50/70">
                    <td className="num px-4 py-2.5 text-slate-600">{e.valueDate}</td>
                    <td className="num px-4 py-2.5 text-slate-700">{e.accountCode}</td>
                    <td className="px-4 py-2.5"><Badge value={e.entryType} /></td>
                    <td className="px-4 py-2.5 text-slate-700">{e.description}</td>
                    <td className={`num px-4 py-2.5 text-right font-semibold ${Number(e.amount) < 0 ? 'text-rose-700' : 'text-emerald-700'}`}>
                      {fmtMoney(e.amount, e.currency)}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
