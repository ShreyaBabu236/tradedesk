import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  ArrowLeftRight,
  GitCommitHorizontal,
  LayoutDashboard,
  RefreshCw,
  Wallet,
} from 'lucide-react';
import { api } from './api.js';
import { DashboardView } from './components/DashboardView.jsx';
import { TradesView } from './components/TradesView.jsx';
import { HoldingsView } from './components/HoldingsView.jsx';
import { BreaksView } from './components/BreaksView.jsx';
import { CorporateActionsView } from './components/CorporateActionsView.jsx';

const NAV = [
  { id: 'dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { id: 'trades', label: 'Trades', icon: ArrowLeftRight },
  { id: 'holdings', label: 'Holdings', icon: Wallet },
  { id: 'breaks', label: 'Breaks', icon: AlertTriangle },
  { id: 'corporate-actions', label: 'Corporate Actions', icon: GitCommitHorizontal },
];

export default function App() {
  const [tab, setTab] = useState('dashboard');
  const [dashboard, setDashboard] = useState(null);
  const [accounts, setAccounts] = useState([]);
  const [securities, setSecurities] = useState([]);
  const [refreshKey, setRefreshKey] = useState(0);
  const [toast, setToast] = useState(null);
  const [loading, setLoading] = useState(true);

  const notify = (type, message) => {
    setToast({ type, message });
    window.clearTimeout(window.__tdToast);
    window.__tdToast = window.setTimeout(() => setToast(null), 4500);
  };

  const loadAll = async () => {
    try {
      const [dash, accs, secs] = await Promise.all([
        api.getDashboard(),
        api.getAccounts(),
        api.getSecurities(),
      ]);
      setDashboard(dash);
      setAccounts(accs);
      setSecurities(secs);
      setRefreshKey((k) => k + 1);
    } catch (err) {
      notify('error', `Failed to reach TradeDesk API: ${err.message}`);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const currentNav = NAV.find((n) => n.id === tab);

  return (
    <div className="flex min-h-screen bg-slate-50">
      {/* Sidebar */}
      <aside className="flex w-60 shrink-0 flex-col bg-slate-900 text-slate-200">
        <div className="flex items-center gap-2.5 border-b border-slate-800 px-5 py-5">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-500 font-bold text-white">
            TD
          </div>
          <div>
            <h1 className="text-sm font-semibold tracking-tight text-white">TradeDesk</h1>
            <p className="text-[11px] text-slate-400">Back-Office Ops</p>
          </div>
        </div>

        <nav className="flex-1 space-y-1 p-3">
          {NAV.map((item) => {
            const Icon = item.icon;
            const active = tab === item.id;
            return (
              <button
                key={item.id}
                onClick={() => setTab(item.id)}
                className={`flex w-full items-center justify-between rounded-lg px-3 py-2.5 text-left text-sm font-medium transition ${
                  active ? 'bg-slate-800 text-white' : 'text-slate-400 hover:bg-slate-800/60 hover:text-slate-200'
                }`}
              >
                <span className="flex items-center gap-2.5">
                  <Icon className="h-4 w-4" />
                  {item.label}
                </span>
                {item.id === 'breaks' && dashboard?.openBreaks > 0 && (
                  <span className="num rounded-full bg-rose-500 px-1.5 py-0.5 text-[10px] font-bold text-white">
                    {dashboard.openBreaks}
                  </span>
                )}
              </button>
            );
          })}
        </nav>

        <div className="border-t border-slate-800 px-5 py-3 text-[11px] text-slate-500">
          H2 PostgreSQL Mode · No Auth
        </div>
      </aside>

      {/* Main content */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex items-center justify-between border-b border-slate-200 bg-white px-6 py-4">
          <div>
            <h2 className="text-lg font-semibold text-slate-900">{currentNav?.label}</h2>
          </div>
          <button
            onClick={loadAll}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </header>

        <main className="flex-1 p-6">
          {toast && (
            <div
              className={`mb-4 rounded-lg border px-4 py-2.5 text-xs font-medium ${
                toast.type === 'error'
                  ? 'border-rose-200 bg-rose-50 text-rose-800'
                  : toast.type === 'success'
                  ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
                  : 'border-sky-200 bg-sky-50 text-sky-800'
              }`}
            >
              {toast.message}
            </div>
          )}

          {loading ? (
            <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
              Loading TradeDesk…
            </div>
          ) : (
            <>
              {tab === 'dashboard' && <DashboardView dashboard={dashboard} onNavigate={setTab} />}
              {tab === 'trades' && (
                <TradesView
                  accounts={accounts}
                  securities={securities}
                  onDataChanged={loadAll}
                  notify={notify}
                />
              )}
              {tab === 'holdings' && (
                <HoldingsView
                  accounts={accounts}
                  securities={securities}
                  refreshKey={refreshKey}
                  notify={notify}
                />
              )}
              {tab === 'breaks' && <BreaksView onDataChanged={loadAll} notify={notify} />}
              {tab === 'corporate-actions' && (
                <CorporateActionsView
                  securities={securities}
                  onDataChanged={loadAll}
                  notify={notify}
                />
              )}
            </>
          )}
        </main>
      </div>
    </div>
  );
}
