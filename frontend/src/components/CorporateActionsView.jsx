import { useEffect, useState } from 'react';
import { AlertTriangle, CheckCircle2, Eye, History, Plus, RotateCcw, X } from 'lucide-react';
import { api } from '../api.js';
import { Badge, fmtMoney, fmtNum, fmtPrice } from './Badge.jsx';

const EMPTY_FORM = {
  actionRef: '',
  symbol: 'AAPL',
  actionType: 'DIVIDEND',
  exDate: '2026-12-28',
  recordDate: '2026-12-29',
  payDate: '2026-12-30',
  cashRate: '0.50',
  ratioNumerator: '',
  ratioDenominator: '',
  cashInLieuPrice: '',
  description: '',
};

function formatTerms(ca) {
  if (ca.actionType === 'DIVIDEND') {
    return `${fmtPrice(ca.cashRate)} / sh`;
  }
  const suffix = ca.actionType === 'STOCK_SPLIT' ? 'split' : 'bonus';
  return `${fmtNum(ca.ratioNumerator)} for ${fmtNum(ca.ratioDenominator)} ${suffix}`;
}

export function CorporateActionsView({ securities, onDataChanged, notify }) {
  const [actions, setActions] = useState([]);
  const [loading, setLoading] = useState(true);

  // Create modal
  const [showCreate, setShowCreate] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [formError, setFormError] = useState('');
  const [creating, setCreating] = useState(false);

  // Preview & Apply modal
  const [previewData, setPreviewData] = useState(null);
  const [cilInput, setCilInput] = useState('');
  const [previewError, setPreviewError] = useState('');
  const [previewLoading, setPreviewLoading] = useState(false);
  const [applying, setApplying] = useState(false);

  // Reverse Preview modal
  const [revPreview, setRevPreview] = useState(null);
  const [reversing, setReversing] = useState(false);

  // History modal
  const [historyAction, setHistoryAction] = useState(null);
  const [historyRows, setHistoryRows] = useState([]);

  const loadActions = async () => {
    try {
      const data = await api.getCorporateActions();
      setActions(data);
    } catch (err) {
      notify('error', err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadActions();
  }, []);

  const openPreview = async (action, overridePrice) => {
    setPreviewError('');
    setPreviewLoading(true);
    try {
      const priceToUse = overridePrice !== undefined ? overridePrice : (action.cashInLieuPrice ?? '');
      const data = await api.previewCorporateAction(action.id, priceToUse);
      setPreviewData(data);
      setCilInput(priceToUse === null ? '' : String(priceToUse));
    } catch (err) {
      setPreviewError(err.message);
      notify('error', err.message);
    } finally {
      setPreviewLoading(false);
    }
  };

  const recalculatePreview = async (e) => {
    e.preventDefault();
    if (!previewData) return;
    await openPreview(previewData.action, cilInput.trim());
  };

  const confirmApply = async () => {
    if (!previewData) return;
    setApplying(true);
    setPreviewError('');
    try {
      const priceArg = cilInput.trim() !== '' ? cilInput.trim() : null;
      const res = await api.applyCorporateAction(previewData.action.id, priceArg);
      notify(
        'success',
        `Applied ${res.action.actionRef} to ${res.applications.length} eligible account(s).`
      );
      setPreviewData(null);
      await loadActions();
      onDataChanged();
    } catch (err) {
      setPreviewError(err.message);
    } finally {
      setApplying(false);
    }
  };

  const openReversePreview = async (action) => {
    try {
      const data = await api.previewReverseCorporateAction(action.id);
      setRevPreview(data);
    } catch (err) {
      notify('error', err.message);
    }
  };

  const confirmReverse = async () => {
    if (!revPreview) return;
    setReversing(true);
    try {
      const res = await api.reverseCorporateAction(revPreview.action.id);
      notify(
        'success',
        `Reversed ${res.action.actionRef} with ${res.applications.length} offsetting record(s).`
      );
      setRevPreview(null);
      await loadActions();
      onDataChanged();
    } catch (err) {
      notify('error', err.message);
      // Refresh preview so blocking reasons are shown
      openReversePreview(revPreview.action);
    } finally {
      setReversing(false);
    }
  };

  const openHistory = async (action) => {
    try {
      const rows = await api.getCorporateActionApplications(action.id);
      setHistoryAction(action);
      setHistoryRows(rows);
    } catch (err) {
      notify('error', err.message);
    }
  };

  const handleCreate = async (e) => {
    e.preventDefault();
    setFormError('');
    setCreating(true);
    try {
      const payload = {
        actionRef: form.actionRef.trim(),
        symbol: form.symbol,
        actionType: form.actionType,
        exDate: form.exDate,
        recordDate: form.recordDate,
        payDate: form.payDate,
        cashRate: form.actionType === 'DIVIDEND' ? (form.cashRate.trim() || null) : null,
        ratioNumerator: form.actionType !== 'DIVIDEND' ? (form.ratioNumerator.trim() || null) : null,
        ratioDenominator: form.actionType !== 'DIVIDEND' ? (form.ratioDenominator.trim() || null) : null,
        cashInLieuPrice:
          form.actionType !== 'DIVIDEND' && form.cashInLieuPrice.trim() !== ''
            ? form.cashInLieuPrice.trim()
            : null,
        description: form.description.trim() || null,
      };
      const created = await api.createCorporateAction(payload);
      notify('success', `Created ${created.actionRef} (${created.actionType}).`);
      setShowCreate(false);
      setForm(EMPTY_FORM);
      await loadActions();
    } catch (err) {
      setFormError(err.message);
    } finally {
      setCreating(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="rounded-xl border border-slate-200 bg-white shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 px-5 py-4">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">Corporate Actions ({actions.length})</h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Dividends, stock splits, and bonus issues. Record-date eligibility uses settled trade history; preview is required before applying or reversing.
            </p>
          </div>
          <button
            type="button"
            onClick={() => {
              setFormError('');
              setShowCreate(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white hover:bg-slate-800"
          >
            <Plus className="h-3.5 w-3.5" /> New Corporate Action
          </button>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-[11px] uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-4 py-2.5 font-semibold">Ref</th>
                <th className="px-4 py-2.5 font-semibold">Symbol</th>
                <th className="px-4 py-2.5 font-semibold">Type</th>
                <th className="px-4 py-2.5 font-semibold">Terms</th>
                <th className="px-4 py-2.5 font-semibold">Record Date</th>
                <th className="px-4 py-2.5 font-semibold">Pay Date</th>
                <th className="px-4 py-2.5 text-right font-semibold">CIL Price</th>
                <th className="px-4 py-2.5 font-semibold">Status</th>
                <th className="px-4 py-2.5 font-semibold">Description</th>
                <th className="px-4 py-2.5 text-right font-semibold">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-slate-500">Loading corporate actions…</td>
                </tr>
              ) : actions.length === 0 ? (
                <tr>
                  <td colSpan={10} className="px-4 py-8 text-center text-slate-500">No corporate actions found.</td>
                </tr>
              ) : (
                actions.map((ca) => (
                  <tr key={ca.id} className="hover:bg-slate-50/70">
                    <td className="num px-4 py-2.5 font-semibold text-slate-900">{ca.actionRef}</td>
                    <td className="num px-4 py-2.5 font-semibold text-slate-900">{ca.symbol}</td>
                    <td className="px-4 py-2.5"><Badge value={ca.actionType} /></td>
                    <td className="num px-4 py-2.5 text-slate-800">{formatTerms(ca)}</td>
                    <td className="num px-4 py-2.5 text-slate-600">{ca.recordDate}</td>
                    <td className="num px-4 py-2.5 text-slate-600">{ca.payDate}</td>
                    <td className="num px-4 py-2.5 text-right text-slate-700">
                      {ca.cashInLieuPrice != null ? fmtPrice(ca.cashInLieuPrice) : '—'}
                    </td>
                    <td className="px-4 py-2.5"><Badge value={ca.status} /></td>
                    <td className="max-w-xs truncate px-4 py-2.5 text-slate-600" title={ca.description}>
                      {ca.description || '—'}
                    </td>
                    <td className="px-4 py-2.5 text-right">
                      <div className="inline-flex items-center gap-1.5">
                        {ca.status === 'ANNOUNCED' && (
                          <button
                            onClick={() => openPreview(ca)}
                            disabled={previewLoading}
                            className="inline-flex items-center gap-1 rounded border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-[11px] font-medium text-indigo-700 hover:bg-indigo-100"
                          >
                            <Eye className="h-3 w-3" /> Preview &amp; Apply
                          </button>
                        )}
                        {ca.status === 'APPLIED' && (
                          <button
                            onClick={() => openReversePreview(ca)}
                            className="inline-flex items-center gap-1 rounded border border-rose-200 bg-rose-50 px-2.5 py-1 text-[11px] font-medium text-rose-700 hover:bg-rose-100"
                          >
                            <RotateCcw className="h-3 w-3" /> Reverse
                          </button>
                        )}
                        {(ca.status === 'APPLIED' || ca.status === 'REVERSED') && (
                          <button
                            onClick={() => openHistory(ca)}
                            className="inline-flex items-center gap-1 rounded border border-slate-300 bg-white px-2 py-1 text-[11px] font-medium text-slate-700 hover:bg-slate-50"
                          >
                            <History className="h-3 w-3" /> History
                          </button>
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

      {/* Create Corporate Action Modal */}
      {showCreate && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-xl rounded-xl border border-slate-200 bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
              <h3 className="text-sm font-semibold text-slate-900">Create Corporate Action</h3>
              <button onClick={() => setShowCreate(false)} className="text-slate-400 hover:text-slate-600">
                <X className="h-4 w-4" />
              </button>
            </div>
            <form onSubmit={handleCreate} className="space-y-4 p-5">
              {formError && (
                <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                  {formError}
                </div>
              )}
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Action Ref *</label>
                  <input
                    required
                    placeholder="CA-2026-005"
                    value={form.actionRef}
                    onChange={(e) => setForm((f) => ({ ...f, actionRef: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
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
                <div className="sm:col-span-2">
                  <label className="mb-1 block text-xs font-medium text-slate-700">Action Type *</label>
                  <select
                    value={form.actionType}
                    onChange={(e) => setForm((f) => ({ ...f, actionType: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  >
                    <option value="DIVIDEND">DIVIDEND (Cash dividend per share)</option>
                    <option value="STOCK_SPLIT">STOCK_SPLIT (e.g. 2-for-1 forward, 1-for-2 reverse)</option>
                    <option value="BONUS_ISSUE">BONUS_ISSUE (e.g. 1 bonus share for 5 held)</option>
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Ex-Date *</label>
                  <input
                    required
                    type="date"
                    value={form.exDate}
                    onChange={(e) => setForm((f) => ({ ...f, exDate: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Record Date *</label>
                  <input
                    required
                    type="date"
                    value={form.recordDate}
                    onChange={(e) => setForm((f) => ({ ...f, recordDate: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Pay Date *</label>
                  <input
                    required
                    type="date"
                    value={form.payDate}
                    onChange={(e) => setForm((f) => ({ ...f, payDate: e.target.value }))}
                    className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>

                {form.actionType === 'DIVIDEND' ? (
                  <div>
                    <label className="mb-1 block text-xs font-medium text-slate-700">Cash Rate / Share *</label>
                    <input
                      required
                      type="number"
                      step="0.000001"
                      min="0.000001"
                      value={form.cashRate}
                      onChange={(e) => setForm((f) => ({ ...f, cashRate: e.target.value }))}
                      className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                    />
                  </div>
                ) : (
                  <>
                    <div>
                      <label className="mb-1 block text-xs font-medium text-slate-700">
                        Ratio Numerator * <span className="font-normal text-slate-400">({form.actionType === 'STOCK_SPLIT' ? 'new sh' : 'bonus sh'})</span>
                      </label>
                      <input
                        required
                        type="number"
                        step="0.0001"
                        min="0.0001"
                        value={form.ratioNumerator}
                        onChange={(e) => setForm((f) => ({ ...f, ratioNumerator: e.target.value }))}
                        className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-medium text-slate-700">
                        Ratio Denominator * <span className="font-normal text-slate-400">(held sh)</span>
                      </label>
                      <input
                        required
                        type="number"
                        step="0.0001"
                        min="0.0001"
                        value={form.ratioDenominator}
                        onChange={(e) => setForm((f) => ({ ...f, ratioDenominator: e.target.value }))}
                        className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-xs font-medium text-slate-700">
                        Cash-in-Lieu Price <span className="font-normal text-slate-400">(req. if fractions)</span>
                      </label>
                      <input
                        type="number"
                        step="0.000001"
                        min="0.000001"
                        value={form.cashInLieuPrice}
                        onChange={(e) => setForm((f) => ({ ...f, cashInLieuPrice: e.target.value }))}
                        className="num w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                        placeholder="Optional if whole shares only"
                      />
                    </div>
                  </>
                )}
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Description</label>
                <input
                  value={form.description}
                  onChange={(e) => setForm((f) => ({ ...f, description: e.target.value }))}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
                  placeholder="Optional description"
                />
              </div>
              <div className="flex justify-end gap-2 border-t border-slate-100 pt-3">
                <button
                  type="button"
                  onClick={() => setShowCreate(false)}
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={creating}
                  className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                >
                  {creating ? 'Creating…' : 'Create Action'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Mandatory Preview & Apply Modal */}
      {previewData && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[90vh] w-full max-w-5xl overflow-y-auto rounded-xl border border-slate-200 bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-semibold text-slate-900">
                  Preview: {previewData.action.actionRef} ({previewData.action.symbol})
                </h3>
                <Badge value={previewData.action.actionType} />
                <span className="num text-xs text-slate-500">Record date: {previewData.action.recordDate}</span>
              </div>
              <button onClick={() => setPreviewData(null)} className="text-slate-400 hover:text-slate-600">
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="space-y-4 p-5">
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                  <p className="text-[11px] uppercase tracking-wider text-slate-500">Eligible Qty</p>
                  <p className="num mt-1 text-base font-semibold text-slate-900">{fmtNum(previewData.totalEligibleQty)}</p>
                </div>
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                  <p className="text-[11px] uppercase tracking-wider text-slate-500">Whole Share Δ</p>
                  <p className="num mt-1 text-base font-semibold text-slate-900">
                    {Number(previewData.totalWholeShareDelta) > 0 ? '+' : ''}{fmtNum(previewData.totalWholeShareDelta, 0)}
                  </p>
                </div>
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                  <p className="text-[11px] uppercase tracking-wider text-slate-500">Fractional Qty</p>
                  <p className="num mt-1 text-base font-semibold text-amber-700">{fmtNum(previewData.totalFractionalQty, 6)}</p>
                </div>
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                  <p className="text-[11px] uppercase tracking-wider text-slate-500">Total Cash Credit</p>
                  <p className="num mt-1 text-base font-semibold text-emerald-700">{fmtMoney(previewData.totalCashCredit)}</p>
                </div>
              </div>

              {previewData.hasFractions && (
                <form onSubmit={recalculatePreview} className="flex flex-wrap items-center gap-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs">
                  <AlertTriangle className="h-4 w-4 shrink-0 text-amber-700" />
                  <span className="text-amber-900">
                    Fractional shares detected. Specify <strong>cash_in_lieu_price</strong> (does not default to last price):
                  </span>
                  <input
                    type="number"
                    step="0.000001"
                    min="0.000001"
                    value={cilInput}
                    onChange={(e) => setCilInput(e.target.value)}
                    placeholder="e.g. 485.00"
                    className="num w-36 rounded-md border border-amber-300 bg-white px-2.5 py-1.5 text-xs text-slate-900"
                  />
                  <button
                    type="submit"
                    disabled={previewLoading}
                    className="rounded-md bg-amber-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-amber-800 disabled:opacity-50"
                  >
                    Recalculate
                  </button>
                </form>
              )}

              {(previewError || (!previewData.canApply && previewData.applyBlockedReason)) && (
                <div className="rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-700">
                  {previewError || previewData.applyBlockedReason}
                </div>
              )}

              <div className="overflow-x-auto rounded-lg border border-slate-200">
                <table className="w-full text-left text-xs">
                  <thead className="bg-slate-50 text-[11px] uppercase tracking-wider text-slate-500">
                    <tr>
                      <th className="px-3 py-2 font-semibold">Account</th>
                      <th className="px-3 py-2 text-right font-semibold">Eligible (History)</th>
                      <th className="px-3 py-2 text-right font-semibold">Raw Total</th>
                      <th className="px-3 py-2 text-right font-semibold">Floored Total</th>
                      <th className="px-3 py-2 text-right font-semibold">Whole Δ</th>
                      <th className="px-3 py-2 text-right font-semibold">Frac. Qty</th>
                      <th className="px-3 py-2 text-right font-semibold">CIL Cash</th>
                      <th className="px-3 py-2 text-right font-semibold">Div. Cash</th>
                      <th className="px-3 py-2 text-right font-semibold">Avg Cost</th>
                      <th className="px-3 py-2 text-right font-semibold">Holding (Cur → Proj)</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {previewData.lines.length === 0 ? (
                      <tr>
                        <td colSpan={10} className="px-3 py-6 text-center text-slate-500">
                          No accounts hold settled shares as of {previewData.action.recordDate}.
                        </td>
                      </tr>
                    ) : (
                      previewData.lines.map((line) => (
                        <tr key={line.accountId} className="hover:bg-slate-50">
                          <td className="px-3 py-2">
                            <span className="num font-semibold text-slate-900">{line.accountCode}</span>
                            <span className="ml-1.5 text-slate-400">{line.accountName}</span>
                          </td>
                          <td className="num px-3 py-2 text-right font-medium text-slate-900" title={`Trades: ${line.tradeSettledQty}, Prior CA: ${line.priorCaDelta}`}>
                            {fmtNum(line.eligibleQty)}
                          </td>
                          <td className="num px-3 py-2 text-right text-slate-600">{fmtNum(line.newTotalRaw, 6)}</td>
                          <td className="num px-3 py-2 text-right text-slate-800">{fmtNum(line.roundedTotalQty, 0)}</td>
                          <td className={`num px-3 py-2 text-right font-semibold ${Number(line.wholeShareDelta) < 0 ? 'text-rose-700' : 'text-emerald-700'}`}>
                            {Number(line.wholeShareDelta) > 0 ? '+' : ''}{fmtNum(line.wholeShareDelta, 0)}
                          </td>
                          <td className="num px-3 py-2 text-right text-amber-700">{fmtNum(line.fractionalQty, 6)}</td>
                          <td className="num px-3 py-2 text-right text-teal-700">{fmtMoney(line.fractionalCashAmount)}</td>
                          <td className="num px-3 py-2 text-right text-emerald-700">{fmtMoney(line.dividendCashAmount)}</td>
                          <td className="num px-3 py-2 text-right text-slate-600">
                            {fmtPrice(line.prevAvgCost)} → {fmtPrice(line.newAvgCost)}
                          </td>
                          <td className="num px-3 py-2 text-right text-slate-800">
                            {fmtNum(line.currentHoldingSettledQty)} → <strong>{fmtNum(line.projectedHoldingSettledQty)}</strong>
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>

              <div className="flex items-center justify-end gap-2 border-t border-slate-100 pt-3">
                <button
                  type="button"
                  onClick={() => setPreviewData(null)}
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={confirmApply}
                  disabled={!previewData.canApply || applying || previewLoading}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-2 text-xs font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
                >
                  <CheckCircle2 className="h-3.5 w-3.5" /> {applying ? 'Applying…' : 'Confirm Apply'}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Reverse Preview Modal */}
      {revPreview && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-2xl rounded-xl border border-slate-200 bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
              <h3 className="text-sm font-semibold text-slate-900">
                Reverse Corporate Action: {revPreview.action.actionRef} ({revPreview.action.symbol})
              </h3>
              <button onClick={() => setRevPreview(null)} className="text-slate-400 hover:text-slate-600">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="space-y-4 p-5">
              <p className="text-xs text-slate-600">
                Reversal appends offsetting <span className="num font-medium">REVERSAL</span> application rows and <span className="num font-medium">CA_REVERSAL</span> cash ledger rows without deleting originals.
              </p>

              <div className="grid grid-cols-2 gap-3">
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                  <p className="text-[11px] uppercase tracking-wider text-slate-500">Offsetting Share Δ</p>
                  <p className="num mt-1 text-base font-semibold text-slate-900">
                    {Number(revPreview.totalShareDeltaReversal) > 0 ? '+' : ''}{fmtNum(revPreview.totalShareDeltaReversal, 0)}
                  </p>
                </div>
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                  <p className="text-[11px] uppercase tracking-wider text-slate-500">Offsetting Cash</p>
                  <p className="num mt-1 text-base font-semibold text-rose-700">{fmtMoney(revPreview.totalCashReversal)}</p>
                </div>
              </div>

              {!revPreview.canReverse && (
                <div className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs text-rose-800">
                  <p className="font-semibold">Reversal is blocked:</p>
                  <ul className="mt-1 list-disc pl-5 space-y-0.5">
                    {revPreview.blockingReasons.map((reason) => (
                      <li key={reason}>{reason}</li>
                    ))}
                  </ul>
                </div>
              )}

              <div className="flex justify-end gap-2 border-t border-slate-100 pt-3">
                <button
                  type="button"
                  onClick={() => setRevPreview(null)}
                  className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={confirmReverse}
                  disabled={!revPreview.canReverse || reversing}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-rose-600 px-4 py-2 text-xs font-medium text-white hover:bg-rose-700 disabled:opacity-50"
                >
                  <RotateCcw className="h-3.5 w-3.5" /> {reversing ? 'Reversing…' : 'Confirm Reverse'}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Application / Reversal Audit History Modal */}
      {historyAction && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[85vh] w-full max-w-4xl overflow-y-auto rounded-xl border border-slate-200 bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
              <h3 className="text-sm font-semibold text-slate-900">
                Application &amp; Reversal Audit Log: {historyAction.actionRef}
              </h3>
              <button onClick={() => setHistoryAction(null)} className="text-slate-400 hover:text-slate-600">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="overflow-x-auto p-5">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-[11px] uppercase tracking-wider text-slate-500">
                  <tr>
                    <th className="px-3 py-2 font-semibold">ID</th>
                    <th className="px-3 py-2 font-semibold">Kind</th>
                    <th className="px-3 py-2 font-semibold">Account</th>
                    <th className="px-3 py-2 text-right font-semibold">Eligible</th>
                    <th className="px-3 py-2 text-right font-semibold">Whole Δ</th>
                    <th className="px-3 py-2 text-right font-semibold">Frac. Qty</th>
                    <th className="px-3 py-2 text-right font-semibold">CIL Cash</th>
                    <th className="px-3 py-2 text-right font-semibold">Div. Cash</th>
                    <th className="px-3 py-2 text-right font-semibold">Avg Cost</th>
                    <th className="px-3 py-2 font-semibold">Reversal Of</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {historyRows.map((r) => (
                    <tr key={r.id}>
                      <td className="num px-3 py-2 text-slate-500">#{r.id}</td>
                      <td className="px-3 py-2"><Badge value={r.entryKind} /></td>
                      <td className="num px-3 py-2 font-medium text-slate-900">{r.accountCode}</td>
                      <td className="num px-3 py-2 text-right">{fmtNum(r.eligibleQty)}</td>
                      <td className="num px-3 py-2 text-right font-semibold">{Number(r.wholeShareDelta) > 0 ? '+' : ''}{fmtNum(r.wholeShareDelta, 0)}</td>
                      <td className="num px-3 py-2 text-right">{fmtNum(r.fractionalQty, 6)}</td>
                      <td className="num px-3 py-2 text-right">{fmtMoney(r.fractionalCashAmount)}</td>
                      <td className="num px-3 py-2 text-right">{fmtMoney(r.cashAmount)}</td>
                      <td className="num px-3 py-2 text-right text-slate-600">{fmtPrice(r.prevAvgCost)} → {fmtPrice(r.newAvgCost)}</td>
                      <td className="num px-3 py-2 text-slate-500">{r.reversalOfId ? `#${r.reversalOfId}` : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
