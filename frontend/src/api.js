const API_BASE = '/api';

async function request(path, options = {}) {
  const res = await fetch(`${API_BASE}${path}`, options);
  const contentType = res.headers.get('content-type') || '';
  const data = contentType.includes('application/json') ? await res.json() : await res.text();
  if (!res.ok) {
    const message = typeof data === 'object' && data?.message ? data.message : `Request failed (${res.status})`;
    const err = new Error(message);
    err.code = typeof data === 'object' ? data?.code : 'HTTP_ERROR';
    err.status = res.status;
    throw err;
  }
  return data;
}

export const api = {
  getDashboard: () => request('/dashboard'),
  getAccounts: () => request('/accounts'),
  getSecurities: () => request('/securities'),
  getTrades: (params = {}) => {
    const qs = new URLSearchParams(Object.entries(params).filter(([, v]) => v)).toString();
    return request(`/trades${qs ? `?${qs}` : ''}`);
  },
  previewSettlement: (tradeDate) => request(`/trades/settlement-preview?tradeDate=${encodeURIComponent(tradeDate)}`),
  bookTrade: (payload) =>
    request('/trades', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }),
  uploadTradesCsv: (file) => {
    const form = new FormData();
    form.append('file', file);
    return request('/trades/upload', { method: 'POST', body: form });
  },
  matchTrade: (id) => request(`/trades/${id}/match`, { method: 'POST' }),
  settleTrade: (id) => request(`/trades/${id}/settle`, { method: 'POST' }),
  failTrade: (id, notes) =>
    request(`/trades/${id}/fail`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ notes }),
    }),
  cancelTrade: (id, notes) =>
    request(`/trades/${id}/cancel`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ notes }),
    }),
  getHoldings: (params = {}) => {
    const qs = new URLSearchParams(Object.entries(params).filter(([, v]) => v)).toString();
    return request(`/holdings${qs ? `?${qs}` : ''}`);
  },
  getCashLedger: (accountCode) =>
    request(`/cash-ledger${accountCode ? `?accountCode=${encodeURIComponent(accountCode)}` : ''}`),
  getBreaks: (params = {}) => {
    const qs = new URLSearchParams(Object.entries(params).filter(([, v]) => v)).toString();
    return request(`/breaks${qs ? `?${qs}` : ''}`);
  },
  updateBreak: (id, payload) =>
    request(`/breaks/${id}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }),
  reconcileBrokerCsv: (file, detectedDate) => {
    const form = new FormData();
    form.append('file', file);
    if (detectedDate) form.append('detectedDate', detectedDate);
    return request('/reconciliation/broker-csv', { method: 'POST', body: form });
  },
  getCorporateActions: () => request('/corporate-actions'),
  createCorporateAction: (payload) =>
    request('/corporate-actions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }),
  getCorporateActionApplications: (id) => request(`/corporate-actions/${id}/applications`),
  previewCorporateAction: (id, cashInLieuPrice) => {
    const qs = cashInLieuPrice !== undefined && cashInLieuPrice !== null && cashInLieuPrice !== ''
      ? `?cashInLieuPrice=${encodeURIComponent(cashInLieuPrice)}`
      : '';
    return request(`/corporate-actions/${id}/preview${qs}`);
  },
  applyCorporateAction: (id, cashInLieuPrice) =>
    request(`/corporate-actions/${id}/apply`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        cashInLieuPrice:
          cashInLieuPrice !== undefined && cashInLieuPrice !== null && cashInLieuPrice !== ''
            ? cashInLieuPrice
            : null,
      }),
    }),
  previewReverseCorporateAction: (id) => request(`/corporate-actions/${id}/reverse-preview`),
  reverseCorporateAction: (id) =>
    request(`/corporate-actions/${id}/reverse`, { method: 'POST' }),
};
