import { useEffect, useMemo, useState } from 'react';
import {
  BarChart3,
  BellRing,
  Clock,
  Filter,
  Globe,
  HardHat,
  Layers,
  LogOut,
  Map as MapIcon,
  MapPin,
  PlusCircle,
  Radio,
  RefreshCw,
  ShieldCheck,
  ThumbsUp,
  UserCircle2,
  WifiOff,
  Wrench,
} from 'lucide-react';
import { api, getStoredToken, setStoredToken } from './api';
import {
  CATEGORY_OPTIONS,
  type AuthResponse,
  type ComplaintResponse,
  type Department,
  type UserSummary,
} from './types';
import { CivicMap } from './components/CivicMap';
import { AuthModal } from './components/AuthModal';
import { ReportGrievanceView } from './components/ReportGrievanceView';
import { ComplaintDetailModal } from './components/ComplaintDetailModal';
import { AnalyticsOpen311View } from './components/AnalyticsOpen311View';
import { formatRemaining, SeverityBadge, SlaPill, StatusPill } from './components/SlaBadge';
import { CATEGORY_LABELS_MR, TRANSLATIONS, type Lang } from './utils/i18n';
import { flushOfflineFieldQueue } from './utils/offlineQueue';

type Tab = 'map' | 'report' | 'my' | 'operations' | 'analytics';

export function App() {
  const [tab, setTab] = useState<Tab>('map');
  const [lang, setLang] = useState<Lang>('en');
  const t = TRANSLATIONS[lang];

  const [user, setUser] = useState<UserSummary | null>(null);
  const [showAuth, setShowAuth] = useState(false);

  const [complaints, setComplaints] = useState<ComplaintResponse[]>([]);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [fieldWorkers, setFieldWorkers] = useState<UserSummary[]>([]);
  const [officers, setOfficers] = useState<UserSummary[]>([]);

  const [categoryFilter, setCategoryFilter] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [slaFilter, setSlaFilter] = useState<string>('');
  const [showWards, setShowWards] = useState<boolean>(true);
  const [selectedComplaintId, setSelectedComplaintId] = useState<number | null>(null);
  const [slaRunBanner, setSlaRunBanner] = useState<string | null>(null);

  const [sseConnected, setSseConnected] = useState(false);
  const [isOffline, setIsOffline] = useState(!navigator.onLine);
  const [liveToast, setLiveToast] = useState<{ title: string; body: string } | null>(null);
  const [refreshTick, setRefreshTick] = useState(0);

  async function loadCoreData(currentUser: UserSummary | null = user) {
    try {
      const [list, depts] = await Promise.all([api.listComplaints(), api.listDepartments()]);
      setComplaints(list);
      setDepartments(depts);

      if (currentUser && (currentUser.role === 'OFFICER' || currentUser.role === 'ADMIN')) {
        const [workers, off] = await Promise.all([
          api.listStaff('FIELD_WORKER'),
          api.listStaff('OFFICER'),
        ]);
        setFieldWorkers(workers);
        setOfficers(off);
      } else {
        setFieldWorkers([]);
        setOfficers([]);
      }
      setRefreshTick((v) => v + 1);
    } catch {
      // backend might be starting up
    }
  }

  useEffect(() => {
    if (getStoredToken()) {
      api
        .me()
        .then((u) => {
          setUser(u);
          loadCoreData(u);
        })
        .catch(() => {
          setStoredToken(null);
          loadCoreData(null);
        });
    } else {
      loadCoreData(null);
    }

    const onOnline = async () => {
      setIsOffline(false);
      const synced = await flushOfflineFieldQueue();
      if (synced > 0) {
        setLiveToast({ title: 'Offline Queue Synced', body: `${synced} queued field check-in(s) synced.` });
        loadCoreData();
      }
    };
    const onOffline = () => setIsOffline(true);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);

    const es = new EventSource('/api/events/stream');
    es.addEventListener('connected', () => {
      setSseConnected(true);
    });
    es.addEventListener('civic-event', (event) => {
      try {
        const data = JSON.parse((event as MessageEvent).data) as { title: string; body: string };
        setLiveToast({ title: data.title, body: data.body });
        loadCoreData();
        setTimeout(() => setLiveToast(null), 6000);
      } catch {
        // ignore malformed event
      }
    });
    es.onerror = () => {
      setSseConnected(false);
    };

    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      es.close();
    };
  }, []);

  function handleAuthenticated(auth: AuthResponse) {
    setStoredToken(auth.token);
    setUser(auth.user);
    loadCoreData(auth.user);
  }

  function handleLogout() {
    setStoredToken(null);
    setUser(null);
    setFieldWorkers([]);
    setOfficers([]);
    if (tab === 'my' || tab === 'operations') {
      setTab('map');
    }
  }

  async function handleRunSlaCheck() {
    try {
      const res = await api.evaluateSla();
      setSlaRunBanner(`SLA Engine evaluated all open tickets (${res.transitionsTriggered} escalations/warnings updated).`);
      await loadCoreData();
    } catch (err) {
      setSlaRunBanner(err instanceof Error ? err.message : 'SLA evaluation requires Officer/Admin role.');
    }
  }

  const filteredComplaints = useMemo(() => {
    return complaints.filter((c) => {
      if (categoryFilter && c.category !== categoryFilter) return false;
      if (statusFilter && c.status !== statusFilter) return false;
      if (slaFilter && c.slaStatus !== slaFilter) return false;
      return true;
    });
  }, [complaints, categoryFilter, statusFilter, slaFilter]);

  const myComplaints = useMemo(() => {
    if (!user) return [];
    return complaints.filter((c) => c.citizenId === user.id);
  }, [complaints, user]);

  const operationalQueue = useMemo(() => {
    const active = complaints.filter(
      (c) => c.status !== 'CLOSED' && c.status !== 'DUPLICATE_LINKED'
    );
    if (user?.role === 'FIELD_WORKER') {
      const mine = active.filter((c) => c.assignedFieldWorkerId === user.id);
      return mine.length > 0 ? mine : active;
    }
    return [...active].sort((a, b) => a.secondsRemaining - b.secondsRemaining);
  }, [complaints, user]);

  return (
    <div className="min-h-screen flex flex-col bg-slate-50 text-slate-900 overflow-x-hidden">
      {/* Top Municipal Navigation Bar */}
      <header className="sticky top-0 z-40 bg-slate-900 text-white border-b border-slate-800 shadow-sm">
        <div className="max-w-7xl mx-auto px-3 sm:px-6 h-16 flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5 shrink-0 min-w-0">
            <div className="w-8 h-8 rounded-xl bg-blue-600 flex items-center justify-center shadow-inner shrink-0">
              <ShieldCheck className="w-4 h-4 text-white" />
            </div>
            <div className="min-w-0">
              <div className="font-bold text-sm lg:text-base tracking-tight leading-none truncate">{t.brand}</div>
              <div className="hidden xl:block text-[11px] text-slate-400 mt-0.5">{t.subtitle}</div>
            </div>
          </div>

          <nav className="hidden md:flex items-center gap-0.5 lg:gap-1 text-xs font-semibold shrink-0">
            <NavTab active={tab === 'map'} onClick={() => setTab('map')} icon={<MapIcon className="w-3.5 h-3.5" />} label={t.tabMap} />
            <NavTab active={tab === 'report'} onClick={() => setTab('report')} icon={<PlusCircle className="w-3.5 h-3.5" />} label={t.tabReport} />
            <NavTab active={tab === 'my'} onClick={() => setTab('my')} icon={<UserCircle2 className="w-3.5 h-3.5" />} label={t.tabMy} />
            <NavTab active={tab === 'operations'} onClick={() => setTab('operations')} icon={<Wrench className="w-3.5 h-3.5" />} label={t.tabOps} />
            <NavTab active={tab === 'analytics'} onClick={() => setTab('analytics')} icon={<BarChart3 className="w-3.5 h-3.5" />} label={t.tabAnalytics} />
          </nav>

          <div className="flex items-center gap-1.5 shrink-0">
            <button
              type="button"
              onClick={() => setLang((prev) => (prev === 'en' ? 'mr' : 'en'))}
              className="inline-flex items-center gap-1 px-2 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 border border-slate-700 text-[11px] font-semibold text-slate-200 whitespace-nowrap"
              title="Toggle English / Marathi"
            >
              <Globe className="w-3.5 h-3.5 text-sky-400" />
              <span>{lang === 'en' ? 'मराठी' : 'EN'}</span>
            </button>

            {user ? (
              <div className="flex items-center gap-1.5 bg-slate-800 px-2.5 py-1 rounded-xl border border-slate-700 whitespace-nowrap">
                <div className="text-right max-w-[115px] lg:max-w-[155px]">
                  <div className="text-xs font-semibold leading-none truncate">{user.fullName}</div>
                  <div className="text-[10px] text-emerald-400 font-mono mt-0.5 truncate">
                    {user.role} {user.verificationStatus === 'VERIFIED' ? '• VERIFIED' : '• OTP'}
                  </div>
                </div>
                <button
                  onClick={() => setShowAuth(true)}
                  className="text-[11px] px-2 py-1 rounded bg-slate-700 hover:bg-slate-600"
                  title="Switch Account"
                >
                  Switch
                </button>
                <button
                  onClick={handleLogout}
                  className="text-slate-400 hover:text-rose-400 p-0.5"
                  title="Sign Out"
                >
                  <LogOut className="w-3.5 h-3.5" />
                </button>
              </div>
            ) : (
              <button
                onClick={() => setShowAuth(true)}
                className="px-3 py-1.5 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-semibold shadow-sm whitespace-nowrap"
              >
                {t.signInBtn}
              </button>
            )}
          </div>
        </div>

        {/* Mobile Tab Bar */}
        <div className="md:hidden flex overflow-x-auto border-t border-slate-800 px-2 py-1.5 gap-1 text-xs font-semibold">
          <NavTab active={tab === 'map'} onClick={() => setTab('map')} icon={<MapIcon className="w-3.5 h-3.5" />} label={t.tabMap} />
          <NavTab active={tab === 'report'} onClick={() => setTab('report')} icon={<PlusCircle className="w-3.5 h-3.5" />} label={t.tabReport} />
          <NavTab active={tab === 'my'} onClick={() => setTab('my')} icon={<UserCircle2 className="w-3.5 h-3.5" />} label={t.tabMy} />
          <NavTab active={tab === 'operations'} onClick={() => setTab('operations')} icon={<Wrench className="w-3.5 h-3.5" />} label={t.tabOps} />
          <NavTab active={tab === 'analytics'} onClick={() => setTab('analytics')} icon={<BarChart3 className="w-3.5 h-3.5" />} label={t.tabAnalytics} />
        </div>
      </header>

      {isOffline && (
        <div className="bg-amber-600 text-white text-xs font-semibold px-4 py-2 text-center flex items-center justify-center gap-2">
          <WifiOff className="w-4 h-4" />
          <span>{t.offlineBanner}</span>
        </div>
      )}

      {/* Live SSE Notification Toast */}
      {liveToast && (
        <div className="fixed bottom-4 right-4 z-50 max-w-sm bg-slate-900 text-white rounded-xl shadow-xl border border-slate-700 p-3.5 flex items-start gap-2.5">
          <BellRing className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
          <div className="text-xs min-w-0">
            <div className="font-bold text-amber-300">{liveToast.title}</div>
            <div className="text-slate-300 mt-0.5 line-clamp-2">{liveToast.body}</div>
          </div>
        </div>
      )}

      {/* Main Content */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6">
        {tab === 'map' && (
          <div className="space-y-6">
            {/* Filter & Legend Bar */}
            <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-4 flex flex-wrap items-center justify-between gap-3">
              <div className="flex flex-wrap items-center gap-2.5">
                <span className="inline-flex items-center gap-1.5 text-xs font-bold text-slate-700">
                  <Filter className="w-4 h-4 text-blue-600" />
                  {t.filters}
                </span>
                <select
                  value={categoryFilter}
                  onChange={(e) => setCategoryFilter(e.target.value)}
                  className="px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs bg-white"
                >
                  <option value="">{t.allCategories}</option>
                  {CATEGORY_OPTIONS.map((c) => (
                    <option key={c.value} value={c.value}>
                      {lang === 'mr' ? CATEGORY_LABELS_MR[c.value] : c.label}
                    </option>
                  ))}
                </select>
                <select
                  value={statusFilter}
                  onChange={(e) => setStatusFilter(e.target.value)}
                  className="px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs bg-white"
                >
                  <option value="">{t.allStatuses}</option>
                  <option value="ASSIGNED">Assigned</option>
                  <option value="IN_PROGRESS">In Progress</option>
                  <option value="RESOLVED">Resolved</option>
                  <option value="CLOSED">Closed</option>
                  <option value="REOPENED">Reopened</option>
                  <option value="DUPLICATE_LINKED">Duplicate Linked</option>
                </select>
                <select
                  value={slaFilter}
                  onChange={(e) => setSlaFilter(e.target.value)}
                  className="px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs bg-white"
                >
                  <option value="">{t.allSla}</option>
                  <option value="ON_TRACK">On Track</option>
                  <option value="AT_RISK">At Risk</option>
                  <option value="BREACHED">Breached</option>
                  <option value="MET">Met</option>
                </select>
                <button
                  type="button"
                  onClick={() => setShowWards((v) => !v)}
                  className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-semibold border ${
                    showWards
                      ? 'bg-indigo-50 border-indigo-300 text-indigo-800'
                      : 'bg-slate-50 border-slate-200 text-slate-600'
                  }`}
                >
                  <Layers className="w-3.5 h-3.5" />
                  {t.wardOverlay}
                </button>
              </div>

              <div className="flex flex-wrap items-center gap-3 text-[11px] font-semibold">
                <span className={`inline-flex items-center gap-1 ${sseConnected ? 'text-emerald-700' : 'text-slate-400'}`}>
                  <Radio className="w-3.5 h-3.5" />
                  {sseConnected ? t.liveStreamLabel : 'Stream Offline'}
                </span>
                <span className="flex items-center gap-1"><span className="w-2.5 h-2.5 rounded-full bg-emerald-600" /> On Track</span>
                <span className="flex items-center gap-1"><span className="w-2.5 h-2.5 rounded-full bg-amber-600" /> At Risk</span>
                <span className="flex items-center gap-1"><span className="w-2.5 h-2.5 rounded-full bg-rose-600" /> Breached</span>
                <button
                  onClick={() => loadCoreData()}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-slate-100 hover:bg-slate-200 text-slate-700"
                >
                  <RefreshCw className="w-3.5 h-3.5" />
                  {t.refresh}
                </button>
              </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
              <div className="lg:col-span-7">
                <CivicMap
                  complaints={filteredComplaints}
                  showWards={showWards}
                  heightClass="h-[480px]"
                  onSelectComplaint={(c) => setSelectedComplaintId(c.id)}
                />
              </div>

              <div className="lg:col-span-5 space-y-3 max-h-[480px] overflow-y-auto pr-1">
                {filteredComplaints.map((c) => (
                  <ComplaintCard
                    key={c.id}
                    complaint={c}
                    lang={lang}
                    onOpen={() => setSelectedComplaintId(c.id)}
                    onUpvote={
                      user
                        ? async () => {
                            try {
                              await api.upvoteComplaint(c.id);
                              loadCoreData();
                            } catch (err) {
                              setLiveToast({
                                title: 'Support Notice',
                                body: err instanceof Error ? err.message : 'Unable to support issue.',
                              });
                              setTimeout(() => setLiveToast(null), 4000);
                            }
                          }
                        : undefined
                    }
                  />
                ))}
                {filteredComplaints.length === 0 && (
                  <div className="p-8 bg-white rounded-2xl border border-slate-200 text-center text-xs text-slate-500">
                    No grievances match the selected filters.
                  </div>
                )}
              </div>
            </div>
          </div>
        )}

        {tab === 'report' && (
          <ReportGrievanceView
            user={user}
            lang={lang}
            onOpenAuth={() => setShowAuth(true)}
            onSubmitted={() => {
              loadCoreData();
            }}
          />
        )}

        {tab === 'my' && (
          <div className="space-y-4">
            {!user ? (
              <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center space-y-3">
                <h2 className="text-base font-bold">Sign in to view your submitted grievances</h2>
                <p className="text-xs text-slate-500">
                  Track SLA resolution deadlines, review completion photos, and rate municipal repairs.
                </p>
                <button
                  onClick={() => setShowAuth(true)}
                  className="px-4 py-2 rounded-xl bg-blue-600 text-white text-xs font-semibold"
                >
                  {t.signInBtn}
                </button>
              </div>
            ) : (
              <>
                <div className="bg-white rounded-2xl border border-slate-200 p-5 flex flex-wrap items-center justify-between gap-4">
                  <div>
                    <h2 className="text-base font-bold text-slate-900">{user.fullName}&apos;s Grievances</h2>
                    <p className="text-xs text-slate-500">
                      Identity: {user.verificationStatus} {user.maskedGovId ? `(${user.maskedGovId})` : ''} &bull;{' '}
                      {user.wardZone}
                    </p>
                  </div>
                  {user.verificationStatus !== 'VERIFIED' && (
                    <button
                      onClick={() => setShowAuth(true)}
                      className="px-3 py-1.5 rounded-lg bg-amber-100 text-amber-900 text-xs font-semibold"
                    >
                      {t.completeVerification}
                    </button>
                  )}
                </div>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  {myComplaints.map((c) => (
                    <ComplaintCard key={c.id} complaint={c} lang={lang} onOpen={() => setSelectedComplaintId(c.id)} />
                  ))}
                  {myComplaints.length === 0 && (
                    <div className="md:col-span-2 p-8 bg-white rounded-2xl border border-slate-200 text-center text-xs text-slate-500">
                      You have not submitted any complaints yet.
                    </div>
                  )}
                </div>
              </>
            )}
          </div>
        )}

        {tab === 'operations' && (
          <div className="space-y-4">
            <div className="bg-white rounded-2xl border border-slate-200 p-5 flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-3">
                <div className="p-2.5 rounded-xl bg-indigo-50 text-indigo-700">
                  <HardHat className="w-5 h-5" />
                </div>
                <div>
                  <h2 className="text-base font-bold text-slate-900">{t.opsHeading}</h2>
                  <p className="text-xs text-slate-500">{t.opsSub}</p>
                </div>
              </div>
              <div className="flex items-center gap-2">
                {user && (user.role === 'OFFICER' || user.role === 'ADMIN') ? (
                  <button
                    onClick={handleRunSlaCheck}
                    className="px-3.5 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-semibold"
                  >
                    {t.runSlaBtn}
                  </button>
                ) : (
                  <button
                    onClick={() => setShowAuth(true)}
                    className="px-3.5 py-2 rounded-xl bg-slate-900 text-white text-xs font-semibold"
                  >
                    Switch to Field Worker / Officer
                  </button>
                )}
              </div>
            </div>

            {slaRunBanner && (
              <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-xs font-semibold text-blue-900">
                {slaRunBanner}
              </div>
            )}

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {operationalQueue.map((c) => (
                <ComplaintCard key={c.id} complaint={c} lang={lang} onOpen={() => setSelectedComplaintId(c.id)} />
              ))}
            </div>
          </div>
        )}

        {tab === 'analytics' && (
          <AnalyticsOpen311View
            lang={lang}
            refreshTick={refreshTick}
            onCreatedViaOpen311={() => loadCoreData()}
          />
        )}
      </main>

      {showAuth && <AuthModal lang={lang} onClose={() => setShowAuth(false)} onAuthenticated={handleAuthenticated} />}

      {selectedComplaintId !== null && (
        <ComplaintDetailModal
          complaintId={selectedComplaintId}
          lang={lang}
          user={user}
          departments={departments}
          fieldWorkers={fieldWorkers}
          officers={officers}
          onClose={() => setSelectedComplaintId(null)}
          onUpdated={() => loadCoreData()}
        />
      )}
    </div>
  );
}

function NavTab({
  active,
  onClick,
  icon,
  label,
}: {
  active: boolean;
  onClick: () => void;
  icon: React.ReactNode;
  label: string;
}) {
  return (
    <button
      onClick={onClick}
      className={`inline-flex items-center gap-1.5 px-2.5 lg:px-3 py-1.5 rounded-xl transition whitespace-nowrap ${
        active ? 'bg-blue-600 text-white' : 'text-slate-300 hover:text-white hover:bg-slate-800'
      }`}
    >
      {icon}
      <span>{label}</span>
    </button>
  );
}

function ComplaintCard({
  complaint: c,
  lang,
  onOpen,
  onUpvote,
}: {
  complaint: ComplaintResponse;
  lang: Lang;
  onOpen: () => void;
  onUpvote?: () => void;
}) {
  return (
    <div
      onClick={onOpen}
      className="bg-white rounded-2xl border border-slate-200 hover:border-blue-300 shadow-sm p-4 cursor-pointer transition space-y-2.5"
    >
      <div className="flex items-start justify-between gap-2">
        <div className="min-w-0">
          <div className="text-[11px] font-mono text-slate-400">
            {c.serviceRequestId} &bull;{' '}
            {lang === 'mr' ? CATEGORY_LABELS_MR[c.category] || c.categoryDisplayName : c.categoryDisplayName}
          </div>
          <h3 className="font-bold text-sm text-slate-900 mt-0.5 line-clamp-1">{c.title}</h3>
        </div>
        <SeverityBadge severity={c.severity} />
      </div>

      <div className="flex items-center gap-1.5 text-xs text-slate-500">
        <MapPin className="w-3.5 h-3.5 text-slate-400 shrink-0" />
        <span className="truncate">{c.address}</span>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
        <div className="flex flex-wrap items-center gap-1.5">
          <StatusPill status={c.status} lang={lang} />
          <SlaPill status={c.slaStatus} escalationLevel={c.escalationLevel} slaPaused={c.slaPaused} lang={lang} />
        </div>
        <div className="flex items-center gap-2 text-xs text-slate-500">
          <span className="inline-flex items-center gap-1 font-medium">
            <Clock className="w-3.5 h-3.5" />
            {formatRemaining(c.secondsRemaining, c.status, c.slaPaused, lang)}
          </span>
          {onUpvote && (
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                onUpvote();
              }}
              className="inline-flex items-center gap-1 px-2 py-0.5 rounded bg-slate-100 hover:bg-blue-100 text-slate-700 font-semibold"
            >
              <ThumbsUp className="w-3 h-3" />
              {c.upvoteCount}
            </button>
          )}
        </div>
      </div>

      <div className="pt-2 border-t border-slate-100 flex items-center justify-between text-[11px] text-slate-500">
        <span>{c.departmentName || 'Unassigned'}</span>
        <span>Worker: {c.assignedFieldWorkerName || 'Pending'}</span>
      </div>
    </div>
  );
}

export default App;
