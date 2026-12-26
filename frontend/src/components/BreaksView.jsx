import { useEffect, useState } from 'react';
import { Download, Upload, X } from 'lucide-react';
import { api } from '../api.js';
import { Badge, fmtPrice } from './Badge.jsx';

export function BreaksView({ onDataChanged, notify }) {
  const [breaks, setBreaks] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [filters, setFilters] = useState({ status: '', breakType: '' });
  const [csvFile, setCsvFile] = useState(null);
  const [detectedDate, setDetectedDate] = useState('2026-12-26');
  const [reconciling, setReconciling] = useState(false);
  const [reconError, setReconError] = useState('');
  const [reconResult, setReconResult] = useState(null);

  const [selected, setSelected] = useState(null);
  const [editStatus, setEditStatus] = useState('RESOLVED');
  const [editNotes, setEditNotes] = useState('');
  const [updateError, setUpdateError] = useState('');
  const [saving, setSaving] = useState(false);

  const loadBreaks = async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await api.getBreaks(filters);
      setBreaks(data);
    } catch (err) {
      setLoadError(err.message);
      notify('error', err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadBreaks();
  }, [filters.status, filters.breakType]);

  const handleRecon = async (e) => {
    e.preventDefault();
    if (!csvFile) return;
    setReconciling(true);
    setReconError('');
    setReconResult(null);
    try {
      const res = await api.reconcileBrokerCsv(csvFile, detectedDate);
      setReconResult(res);
      notify(
        'info',
        `Recon complete: ${res.matchedCount} matched, ${res.breaksCreated} created, ${res.breaksUpdated} updated.`
      );
      await loadBreaks();
      onDataChanged();
    } catch (err) {
      setReconError(err.message);
      notify('error', err.message);
    } finally {
      setReconciling(false);
    }
  };

  const handleUpdate = async (e) => {
    e.preventDefault();
    setSaving(true);
    setUpdateError('');
    try {
      await api.updateBreak(selected.id, { status: editStatus, resolutionNotes: editNotes });
      notify('success', `Break ${selected.breakRef} marked ${editStatus}.`);
      setSelected(null);
      await loadBreaks();
      onDataChanged();
    } catch (err) {
      setUpdateError(err.message);
      notify('error', err.message);
    } finally {
      setSaving(false);
    }
  };

  const downloadSampleBrokerCsv = () => {
    const csv = [
      'trade_ref,account_code,symbol,side,quantity,price,trade_date,settlement_date',
      'TRD-20261221-0003,ACC-1001,AAPL,SELL,50.0000,240.000000,2026-12-21,2026-12-22',
      'TRD-20261222-0007,ACC-1003,JPM,BUY,125.0000,241.250000,2026-12-22,2026-12-23',
      'TRD-20261222-0008,ACC-1003,SPY,BUY,60.0000,591.500000,2026-12-22,2026-12-23',
      'TRD-20261224-0010,ACC-1001,MSFT,BUY,25.0000,418.000000,2026-12-24,2026-12-25',
      'TRD-BRK-ONLY-99,ACC-1001,AAPL,BUY,10.0000,241.000000,2026-12-22,2026-12-23',
    ].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'broker-recon-sample.csv';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Broker CSV Reconciliation</h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Breaks are generated strictly from broker CSV reconciliation — flagging missing internal/broker trades, quantity mismatches, and price mismatches.
            </p>
          </div>
          <button
            type="button"
            onClick={downloadSampleBrokerCsv}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            <Download className="h-3.5 w-3.5" /> Sample Broker CSV
          </button>
        </div>

        <form onSubmit={handleRecon} className="mt-4 flex flex-wrap items-center gap-3 border-t border-slate-100 pt-4">
          <input
            type="file"
            accept=".csv,text/csv"
            onChange={(e) => setCsvFile(e.target.files?.[0] || null)}
            className="block w-full max-w-sm rounded-lg border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs text-slate-700 file:mr-3 file:rounded-md file:border-0 file:bg-slate-200 file:px-2.5 file:py-1 file:text-xs file:font-medium file:text-slate-800"
          />
          <input
            type="date"
            value={detectedDate}
            onChange={(e) => setDetectedDate(e.target.value)}
            className="num rounded-lg border border-slate-300 px-3 py-1.5 text-xs text-slate-700"
          />
          <button
            type="submit"
            disabled={!csvFile || reconciling}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
          >
            <Upload className="h-3.5 w-3.5" /> {reconciling ? 'Reconciling…' : 'Run Reconciliation'}
          </button>
        </form>

        {reconError && (
          <div className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs text-rose-700">
            {reconError}
          </div>
        )}

        {reconResult && (
          <div className="mt-4 flex flex-wrap items-center gap-4 rounded-lg border border-slate-200 bg-slate-50 px-4 py-3 text-xs">
            <span className="text-slate-600">Scope: <span className="num font-medium text-slate-900">{reconResult.scopeStart} → {reconResult.scopeEnd}</span></span>
            <span className="text-slate-600">Broker rows: <span className="num font-semibold text-slate-900">{reconResult.brokerRowCount}</span></span>
            <span className="font-semibold text-emerald-700">Matched: <span className="num">{reconResult.matchedCount}</span></span>
            <span className="font-semibold text-rose-700">Created: <span className="num">{reconResult.breaksCreated}</span></span>
            <span className="font-semibold text-amber-700">Updated open: <span className="num">{reconResult.breaksUpdated}</span></span>
          </div>
        )}
      </div>

      <div className="rounded-xl border border-slate-200 bg-white shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-5 py-3.5">
          <h2 className="text-sm font-semibold text-slate-900">Reconciliation Breaks ({breaks.length})</h2>
          <div className="flex flex-wrap items-center gap-2">
            <select
              value={filters.status}
              onChange={(e) => setFilters((f) => ({ ...f, status: e.target.value }))}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-700"
            >
              <option value="">All Statuses</option>
              {['OPEN', 'INVESTIGATING', 'RESOLVED', 'WAIVED'].map((s) => (
                <option key={s} value={s}>{s}</option>
              ))}
            </select>
            <select
              value={filters.breakType}
              onChange={(e) => setFilters((f) => ({ ...f, breakType: e.target.value }))}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-700"
            >
              <option value="">All Types</option>
              {['MISSING_INTERNAL', 'MISSING_BROKER', 'QUANTITY_MISMATCH', 'PRICE_MISMATCH', 'TRADE_MISMATCH'].map((t) => (
                <option key={t} value={t}>{t.replace(/_/g, ' ')}</option>
              ))}
            </select>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-[11px] uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-4 py-2.5 font-semibold">Break Ref</th>
                <th className="px-4 py-2.5 font-semibold">Type</th>
                <th className="px-4 py-2.5 font-semibold">Trade Ref</th>
                <th className="px-4 py-2.5 font-semibold">Account / Symbol</th>
                <th className="px-4 py-2.5 text-right font-semibold">Internal</th>
                <th className="px-4 py-2.5 text-right font-semibold">Broker</th>
                <th className="px-4 py-2.5 text-right font-semibold">Diff</th>
                <th className="px-4 py-2.5 font-semibold">Status</th>
                <th className="px-4 py-2.5 font-semibold">Details</th>
                <th className="px-4 py-2.5 text-right font-semibold">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-slate-500">Loading breaks…</td>
                </tr>
              ) : loadError ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-rose-700">{loadError}</td>
                </tr>
              ) : breaks.length === 0 ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-slate-500">
                    No breaks found. Upload a broker CSV above to run reconciliation.
                  </td>
                </tr>
              ) : (
                breaks.map((b) => (
                  <tr key={b.id} className="hover:bg-slate-50/70">
                    <td className="num px-4 py-2.5 font-semibold text-slate-900">{b.breakRef}</td>
                    <td className="px-4 py-2.5"><Badge value={b.breakType} /></td>
                    <td className="num px-4 py-2.5 text-slate-800">{b.tradeRef || '—'}</td>
                    <td className="num px-4 py-2.5 text-slate-600">
                      {[b.accountCode, b.symbol].filter(Boolean).join(' · ') || '—'}
                    </td>
                    <td className="num px-4 py-2.5 text-right text-slate-700">{fmtPrice(b.internalValue)}</td>
                    <td className="num px-4 py-2.5 text-right text-slate-700">{fmtPrice(b.externalValue)}</td>
                    <td className="num px-4 py-2.5 text-right font-semibold text-rose-700">{fmtPrice(b.difference)}</td>
                    <td className="px-4 py-2.5"><Badge value={b.status} /></td>
                    <td className="max-w-xs px-4 py-2.5 text-slate-600">
                      <p className="truncate" title={b.description}>{b.description}</p>
                      {b.resolutionNotes && (
                        <p className="mt-0.5 truncate text-[11px] text-emerald-700" title={b.resolutionNotes}>
                          Note: {b.resolutionNotes}
                        </p>
                      )}
                    </td>
                    <td className="px-4 py-2.5 text-right">
                      <button
                        onClick={() => {
                          setSelected(b);
                          setEditStatus(b.status === 'OPEN' ? 'RESOLVED' : b.status);
                          setEditNotes(b.resolutionNotes || '');
                          setUpdateError('');
                        }}
                        className="rounded border border-slate-300 bg-white px-2.5 py-1 text-[11px] font-medium text-slate-700 hover:bg-slate-50"
                      >
                        Update
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {selected && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
              <h3 className="text-sm font-semibold text-slate-900">Update Break {selected.breakRef}</h3>
              <button onClick={() => setSelected(null)} className="text-slate-400 hover:text-slate-600">
                <X className="h-4 w-4" />
              </button>
            </div>
            <form onSubmit={handleUpdate} className="space-y-4 p-5">
              {updateError && (
                <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                  {updateError}
                </div>
              )}
              <div className="rounded-lg bg-slate-50 p-3 text-xs text-slate-600">{selected.description}</div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Status</label>
                <select
                  value={editStatus}
                  onChange={(e) => setEditStatus(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                >
                  {['OPEN', 'INVESTIGATING', 'RESOLVED', 'WAIVED'].map((s) => (
                    <option key={s} value={s}>{s}</option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Resolution Notes</label>
                <textarea
                  rows={3}
                  value={editNotes}
                  onChange={(e) => setEditNotes(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  placeholder="Describe investigation or resolution..."
                />
              </div>
              <div className="flex justify-end gap-2 border-t border-slate-100 pt-3">
                <button
                  type="button"
                  onClick={() => setSelected(null)}
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                >
                  {saving ? 'Saving…' : 'Save Update'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
