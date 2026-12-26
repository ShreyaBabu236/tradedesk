import { useEffect, useState } from 'react';
import { Check, Download, Plus, Upload, X, XCircle } from 'lucide-react';
import { api } from '../api.js';
import { Badge, fmtMoney, fmtNum, fmtPrice } from './Badge.jsx';

const EMPTY_FORM = {
  tradeRef: '',
  accountCode: 'ACC-1001',
  symbol: 'AAPL',
  side: 'BUY',
  quantity: '',
  price: '',
  fees: '0.00',
  counterparty: 'Goldman Sachs',
  tradeDate: '2026-12-25',
  settlementDate: '',
  notes: '',
};

export function TradesView({ accounts, securities, onDataChanged, notify }) {
  const [trades, setTrades] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [filters, setFilters] = useState({ status: '', accountCode: '', symbol: '' });
  const [showBookModal, setShowBookModal] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [settlePreview, setSettlePreview] = useState(null);
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [csvFile, setCsvFile] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState('');
  const [uploadResult, setUploadResult] = useState(null);

  const loadTrades = async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await api.getTrades(filters);
      setTrades(data);
    } catch (err) {
      setLoadError(err.message);
      notify('error', err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadTrades();
  }, [filters.status, filters.accountCode, filters.symbol]);

  useEffect(() => {
    if (!showBookModal || !form.tradeDate) {
      setSettlePreview(null);
      return;
    }
    api.previewSettlement(form.tradeDate)
      .then(setSettlePreview)
      .catch(() => setSettlePreview(null));
  }, [showBookModal, form.tradeDate]);

  const handleBook = async (e) => {
    e.preventDefault();
    setFormError('');
    setSubmitting(true);
    try {
      const payload = {
        tradeRef: form.tradeRef.trim(),
        accountCode: form.accountCode,
        symbol: form.symbol,
        side: form.side,
        quantity: form.quantity === '' ? null : Number(form.quantity),
        price: form.price === '' ? null : Number(form.price),
        fees: form.fees === '' ? 0 : Number(form.fees),
        counterparty: form.counterparty.trim(),
        tradeDate: form.tradeDate,
        settlementDate: form.settlementDate ? form.settlementDate : null,
        notes: form.notes.trim() || null,
      };
      const booked = await api.bookTrade(payload);
      notify('success', `Booked ${booked.tradeRef} (settles ${booked.settlementDate})`);
      setShowBookModal(false);
      setForm(EMPTY_FORM);
      await loadTrades();
      onDataChanged();
    } catch (err) {
      setFormError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleUploadCsv = async (e) => {
    e.preventDefault();
    if (!csvFile) return;
    setUploading(true);
    setUploadError('');
    setUploadResult(null);
    try {
      const res = await api.uploadTradesCsv(csvFile);
      setUploadResult(res);
      notify(
        res.rejectedCount > 0 ? 'info' : 'success',
        `CSV processed: ${res.acceptedCount} accepted, ${res.rejectedCount} rejected.`
      );
      await loadTrades();
      onDataChanged();
    } catch (err) {
      setUploadError(err.message);
      notify('error', err.message);
    } finally {
      setUploading(false);
    }
  };

  const handleLifecycle = async (action, trade) => {
    try {
      if (action === 'match') await api.matchTrade(trade.id);
      if (action === 'settle') await api.settleTrade(trade.id);
      if (action === 'fail') await api.failTrade(trade.id, 'Marked failed from blotter');
      if (action === 'cancel') await api.cancelTrade(trade.id, 'Cancelled from blotter');
      notify('success', `Trade ${trade.tradeRef} updated (${action}).`);
      await loadTrades();
      onDataChanged();
    } catch (err) {
      notify('error', err.message);
    }
  };

  const downloadTemplate = () => {
    const csv = [
      'trade_ref,account_code,symbol,side,quantity,price,fees,counterparty,trade_date,settlement_date,notes',
      'TRD-DEMO-001,ACC-1001,SPY,BUY,10.0000,595.000000,3.00,Goldman Sachs,2026-12-25,,Friday trade -> Mon T+1',
      'TRD-DEMO-002,ACC-1002,AAPL,SELL,2.0000,242.500000,1.50,Morgan Stanley,2026-12-24,,Valid partial sell',
    ].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'trades-template.csv';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      {/* CSV Upload Panel */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Trade CSV Upload</h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Validates fields, checks duplicate <span className="num">trade_ref</span> (file &amp; DB), prevents overselling (including intra-CSV sells), and computes T+1 skipping weekends.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={downloadTemplate}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              <Download className="h-3.5 w-3.5" /> Template
            </button>
            <button
              type="button"
              onClick={() => {
                setFormError('');
                setShowBookModal(true);
              }}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white hover:bg-slate-800"
            >
              <Plus className="h-3.5 w-3.5" /> Book Trade
            </button>
          </div>
        </div>

        <form onSubmit={handleUploadCsv} className="mt-4 flex flex-wrap items-center gap-3 border-t border-slate-100 pt-4">
          <input
            type="file"
            accept=".csv,text/csv"
            onChange={(e) => setCsvFile(e.target.files?.[0] || null)}
            className="block w-full max-w-sm rounded-lg border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs text-slate-700 file:mr-3 file:rounded-md file:border-0 file:bg-slate-200 file:px-2.5 file:py-1 file:text-xs file:font-medium file:text-slate-800"
          />
          <button
            type="submit"
            disabled={!csvFile || uploading}
            className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3.5 py-2 text-xs font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            <Upload className="h-3.5 w-3.5" /> {uploading ? 'Uploading…' : 'Upload CSV'}
          </button>
        </form>

        {uploadError && (
          <div className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs text-rose-700">
            {uploadError}
          </div>
        )}

        {uploadResult && (
          <div className="mt-4 space-y-3 rounded-lg border border-slate-200 bg-slate-50 p-4">
            <div className="flex flex-wrap items-center gap-4 text-xs">
              <span className="font-semibold text-slate-800">Total rows: <span className="num">{uploadResult.totalRows}</span></span>
              <span className="font-semibold text-emerald-700">Accepted: <span className="num">{uploadResult.acceptedCount}</span></span>
              <span className="font-semibold text-rose-700">Rejected: <span className="num">{uploadResult.rejectedCount}</span></span>
            </div>
            {uploadResult.errors.length > 0 && (
              <div className="overflow-x-auto rounded-md border border-rose-200 bg-white">
                <table className="w-full text-left text-xs">
                  <thead className="bg-rose-50 text-rose-800">
                    <tr>
                      <th className="px-3 py-2 font-semibold">Row</th>
                      <th className="px-3 py-2 font-semibold">Trade Ref</th>
                      <th className="px-3 py-2 font-semibold">Validation Error</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-rose-100">
                    {uploadResult.errors.map((err, i) => (
                      <tr key={`${err.rowNumber}-${i}`}>
                        <td className="num px-3 py-1.5 text-slate-700">{err.rowNumber}</td>
                        <td className="num px-3 py-1.5 font-medium text-slate-900">{err.tradeRef || '—'}</td>
                        <td className="px-3 py-1.5 text-rose-700">{err.error}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Filters & Trade Blotter */}
      <div className="rounded-xl border border-slate-200 bg-white shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-5 py-3.5">
          <h2 className="text-sm font-semibold text-slate-900">Trade Blotter ({trades.length})</h2>
          <div className="flex flex-wrap items-center gap-2">
            <select
              value={filters.status}
              onChange={(e) => setFilters((f) => ({ ...f, status: e.target.value }))}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-700"
            >
              <option value="">All Statuses</option>
              {['BOOKED', 'MATCHED', 'SETTLED', 'FAILED', 'CANCELLED'].map((s) => (
                <option key={s} value={s}>{s}</option>
              ))}
            </select>
            <select
              value={filters.accountCode}
              onChange={(e) => setFilters((f) => ({ ...f, accountCode: e.target.value }))}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-700"
            >
              <option value="">All Accounts</option>
              {accounts.map((a) => (
                <option key={a.accountCode} value={a.accountCode}>{a.accountCode}</option>
              ))}
            </select>
            <select
              value={filters.symbol}
              onChange={(e) => setFilters((f) => ({ ...f, symbol: e.target.value }))}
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
                <th className="px-4 py-2.5 font-semibold">Trade Ref</th>
                <th className="px-4 py-2.5 font-semibold">Account</th>
                <th className="px-4 py-2.5 font-semibold">Symbol</th>
                <th className="px-4 py-2.5 font-semibold">Side</th>
                <th className="px-4 py-2.5 text-right font-semibold">Qty</th>
                <th className="px-4 py-2.5 text-right font-semibold">Price</th>
                <th className="px-4 py-2.5 text-right font-semibold">Fees</th>
                <th className="px-4 py-2.5 text-right font-semibold">Net Amount</th>
                <th className="px-4 py-2.5 font-semibold">Trade Date</th>
                <th className="px-4 py-2.5 font-semibold">Settle Date</th>
                <th className="px-4 py-2.5 font-semibold">Status</th>
                <th className="px-4 py-2.5 text-right font-semibold">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={12} className="px-4 py-8 text-center text-slate-500">Loading trades…</td>
                </tr>
              ) : loadError ? (
                <tr>
                  <td colSpan={12} className="px-4 py-8 text-center text-rose-700">{loadError}</td>
                </tr>
              ) : trades.length === 0 ? (
                <tr>
                  <td colSpan={12} className="px-4 py-8 text-center text-slate-500">No trades match the current filters.</td>
                </tr>
              ) : (
                trades.map((t) => (
                  <tr key={t.id} className="hover:bg-slate-50/70">
                    <td className="num px-4 py-2.5 font-semibold text-slate-900">{t.tradeRef}</td>
                    <td className="num px-4 py-2.5 text-slate-600">{t.accountCode}</td>
                    <td className="num px-4 py-2.5 font-semibold text-slate-900">{t.symbol}</td>
                    <td className="px-4 py-2.5"><Badge value={t.side} /></td>
                    <td className="num px-4 py-2.5 text-right text-slate-800">{fmtNum(t.quantity)}</td>
                    <td className="num px-4 py-2.5 text-right text-slate-800">{fmtPrice(t.price)}</td>
                    <td className="num px-4 py-2.5 text-right text-slate-600">{fmtMoney(t.fees)}</td>
                    <td className="num px-4 py-2.5 text-right font-medium text-slate-900">{fmtMoney(t.netAmount)}</td>
                    <td className="num px-4 py-2.5 text-slate-600">{t.tradeDate}</td>
                    <td className="num px-4 py-2.5 text-slate-600">{t.settlementDate}</td>
                    <td className="px-4 py-2.5"><Badge value={t.status} /></td>
                    <td className="px-4 py-2.5 text-right">
                      <div className="inline-flex items-center gap-1">
                        {t.status === 'BOOKED' && (
                          <button
                            onClick={() => handleLifecycle('match', t)}
                            className="rounded border border-indigo-200 bg-indigo-50 px-2 py-1 text-[11px] font-medium text-indigo-700 hover:bg-indigo-100"
                          >
                            Match
                          </button>
                        )}
                        {(t.status === 'BOOKED' || t.status === 'MATCHED') && (
                          <>
                            <button
                              onClick={() => handleLifecycle('settle', t)}
                              className="inline-flex items-center gap-0.5 rounded border border-emerald-200 bg-emerald-50 px-2 py-1 text-[11px] font-medium text-emerald-700 hover:bg-emerald-100"
                            >
                              <Check className="h-3 w-3" /> Settle
                            </button>
                            <button
                              onClick={() => handleLifecycle('fail', t)}
                              className="rounded border border-rose-200 bg-rose-50 px-2 py-1 text-[11px] font-medium text-rose-700 hover:bg-rose-100"
                            >
                              Fail
                            </button>
                            <button
                              onClick={() => handleLifecycle('cancel', t)}
                              title="Cancel trade"
                              className="rounded border border-slate-200 bg-white p-1 text-slate-500 hover:bg-slate-100 hover:text-slate-700"
                            >
                              <XCircle className="h-3.5 w-3.5" />
                            </button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Book Trade Modal */}
      {showBookModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-xl rounded-xl border border-slate-200 bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
              <h3 className="text-sm font-semibold text-slate-900">Book New Trade</h3>
              <button onClick={() => setShowBookModal(false)} className="text-slate-400 hover:text-slate-600">
                <X className="h-4 w-4" />
              </button>
            </div>
            <form onSubmit={handleBook} className="space-y-4 p-5">
              {formError && (
                <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                  {formError}
                </div>
              )}
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Trade Ref *</label>
                  <input
                    required
                    placeholder="TRD-20261226-0101"
                    value={form.tradeRef}
                    onChange={(e) => setForm((f) => ({ ...f, tradeRef: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Counterparty *</label>
                  <input
                    required
                    value={form.counterparty}
                    onChange={(e) => setForm((f) => ({ ...f, counterparty: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Account *</label>
                  <select
                    value={form.accountCode}
                    onChange={(e) => setForm((f) => ({ ...f, accountCode: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  >
                    {accounts.map((a) => (
                      <option key={a.accountCode} value={a.accountCode}>{a.accountCode} — {a.accountName}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Security *</label>
                  <select
                    value={form.symbol}
                    onChange={(e) => setForm((f) => ({ ...f, symbol: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  >
                    {securities.map((s) => (
                      <option key={s.symbol} value={s.symbol}>{s.symbol} — {s.name}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Side *</label>
                  <select
                    value={form.side}
                    onChange={(e) => setForm((f) => ({ ...f, side: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  >
                    <option value="BUY">BUY</option>
                    <option value="SELL">SELL</option>
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Quantity (up to 4 dp) *</label>
                  <input
                    required
                    type="number"
                    step="0.0001"
                    min="0.0001"
                    value={form.quantity}
                    onChange={(e) => setForm((f) => ({ ...f, quantity: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Price (up to 6 dp) *</label>
                  <input
                    required
                    type="number"
                    step="0.000001"
                    min="0"
                    value={form.price}
                    onChange={(e) => setForm((f) => ({ ...f, price: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Fees</label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    value={form.fees}
                    onChange={(e) => setForm((f) => ({ ...f, fees: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Trade Date *</label>
                  <input
                    required
                    type="date"
                    value={form.tradeDate}
                    onChange={(e) => setForm((f) => ({ ...f, tradeDate: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Settlement Date <span className="font-normal text-slate-400">(blank = auto T+1)</span>
                  </label>
                  <input
                    type="date"
                    value={form.settlementDate}
                    onChange={(e) => setForm((f) => ({ ...f, settlementDate: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                  {settlePreview && !form.settlementDate && (
                    <p className="mt-1 text-[11px] text-indigo-600">
                      Auto T+1 (skips weekends): <span className="num font-medium">{settlePreview.settlementDate}</span> ({settlePreview.dayOfWeek})
                    </p>
                  )}
                </div>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Notes</label>
                <input
                  value={form.notes}
                  onChange={(e) => setForm((f) => ({ ...f, notes: e.target.value }))}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  placeholder="Optional trade notes"
                />
              </div>
              <div className="flex justify-end gap-2 border-t border-slate-100 pt-3">
                <button
                  type="button"
                  onClick={() => setShowBookModal(false)}
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                >
                  {submitting ? 'Booking…' : 'Book Trade'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
