import { useEffect, useState } from 'react';
import {
  Activity,
  Award,
  Bell,
  Code2,
  CopyCheck,
  Download,
  Send,
  ShieldAlert,
  TrendingUp,
} from 'lucide-react';
import { api } from '../api';
import type { DashboardSummaryDto, NotificationMessage } from '../types';
import { TRANSLATIONS, type Lang } from '../utils/i18n';

export function AnalyticsOpen311View({
  lang = 'en',
  refreshTick = 0,
  onCreatedViaOpen311,
}: {
  lang?: Lang;
  refreshTick?: number;
  onCreatedViaOpen311?: () => void;
}) {
  const t = TRANSLATIONS[lang];
  const [summary, setSummary] = useState<DashboardSummaryDto | null>(null);
  const [notifications, setNotifications] = useState<NotificationMessage[]>([]);
  const [open311Json, setOpen311Json] = useState<string>('');
  const [open311Endpoint, setOpen311Endpoint] = useState<'services' | 'requests'>('requests');
  const [postingSample, setPostingSample] = useState(false);

  async function loadAll() {
    try {
      const [sum, notifs, o311] = await Promise.all([
        api.analyticsSummary(),
        api.notifications(),
        open311Endpoint === 'services' ? api.open311Services() : api.open311Requests(),
      ]);
      setSummary(sum);
      setNotifications(notifs);
      setOpen311Json(JSON.stringify(o311.slice(0, 6), null, 2));
    } catch {
      // ignore transient error
    }
  }

  useEffect(() => {
    loadAll();
  }, [open311Endpoint, refreshTick]);

  async function handleTestOpen311Post() {
    setPostingSample(true);
    try {
      const receipt = await api.open311CreateRequest({
        service_code: 'STREETLIGHT',
        lat: 18.5314,
        long: 73.8446,
        address_string: 'JM Road near Deccan Gymkhana, Pune',
        description: 'Open311 API sample intake: Flickering streetlight pole outside Deccan Bus Stop.',
        title: 'Open311: Flickering streetlight at Deccan Bus Stop',
        severity: 'MEDIUM',
      });
      setOpen311Json(JSON.stringify(receipt, null, 2));
      onCreatedViaOpen311?.();
      await loadAll();
    } finally {
      setPostingSample(false);
    }
  }

  if (!summary) {
    return <div className="py-12 text-center text-sm text-slate-500">Loading municipal analytics...</div>;
  }

  const maxCat = Math.max(1, ...Object.values(summary.byCategory));
  const maxWard = Math.max(1, ...Object.values(summary.byWard));
  const maxTrend = Math.max(
    1,
    ...(summary.dailyTrends || []).flatMap((d) => [d.submittedCount, d.resolvedCount, d.breachedCount])
  );

  return (
    <div className="space-y-6">
      {/* Action Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-base font-bold text-slate-900">{t.deptLeaderboard}</h2>
          <p className="text-xs text-slate-500">
            Real-time Pune Municipal Corporation SLA accountability &amp; Open311 interoperability
          </p>
        </div>
        <a
          href={api.exportCsvUrl()}
          download="civicpulse-pune-report.csv"
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-xs font-semibold shadow-sm"
        >
          <Download className="w-3.5 h-3.5" />
          {t.exportCsvBtn}
        </a>
      </div>

      {/* KPI Row */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-4">
        <KpiCard label={t.kpiPrimary} value={summary.totalComplaints} sub={`${summary.openComplaints} open`} />
        <KpiCard
          label={t.kpiSla}
          value={`${summary.overallSlaComplianceRate}%`}
          sub={`${summary.breachedSlaCount} breached`}
          accent="text-emerald-700"
        />
        <KpiCard
          label={t.kpiEscalated}
          value={summary.escalatedComplaints}
          sub={`${summary.atRiskSlaCount} at risk`}
          accent="text-rose-700"
        />
        <KpiCard
          label={t.kpiDuplicates}
          value={summary.duplicatesPrevented}
          sub="Merged via Geo+NLP+pHash"
          accent="text-purple-700"
          icon={<CopyCheck className="w-4 h-4 text-purple-600" />}
        />
        <KpiCard
          label={t.kpiAvgRes}
          value={`${summary.avgResolutionHours}h`}
          sub="From intake to fix"
          icon={<Activity className="w-4 h-4 text-blue-600" />}
        />
        <KpiCard
          label={t.kpiRating}
          value={`${summary.avgCitizenRating || '—'}/5`}
          sub={`${summary.resolvedComplaints} resolved`}
          accent="text-amber-700"
        />
      </div>

      {/* 7-Day Submission vs Resolution Trend */}
      {summary.dailyTrends && summary.dailyTrends.length > 0 && (
        <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
              <TrendingUp className="w-4 h-4 text-blue-600" />
              {t.trendHeading}
            </h3>
            <div className="flex items-center gap-3 text-[11px] font-semibold">
              <span className="flex items-center gap-1"><span className="w-2.5 h-2.5 rounded bg-blue-600" /> Submitted</span>
              <span className="flex items-center gap-1"><span className="w-2.5 h-2.5 rounded bg-emerald-600" /> Resolved</span>
              <span className="flex items-center gap-1"><span className="w-2.5 h-2.5 rounded bg-rose-500" /> Breached</span>
            </div>
          </div>
          <div className="grid grid-cols-7 gap-2 items-end h-32 pt-4">
            {summary.dailyTrends.map((d) => (
              <div key={d.date} className="flex flex-col items-center gap-1.5 h-full justify-end">
                <div className="flex items-end gap-1 h-20 w-full justify-center">
                  <div
                    title={`Submitted: ${d.submittedCount}`}
                    className="w-2.5 bg-blue-600 rounded-t transition-all"
                    style={{ height: `${Math.max(4, Math.round((d.submittedCount / maxTrend) * 80))}px` }}
                  />
                  <div
                    title={`Resolved: ${d.resolvedCount}`}
                    className="w-2.5 bg-emerald-600 rounded-t transition-all"
                    style={{ height: `${Math.max(4, Math.round((d.resolvedCount / maxTrend) * 80))}px` }}
                  />
                  <div
                    title={`Breached: ${d.breachedCount}`}
                    className="w-2.5 bg-rose-500 rounded-t transition-all"
                    style={{ height: `${Math.max(4, Math.round((d.breachedCount / maxTrend) * 80))}px` }}
                  />
                </div>
                <span className="text-[10px] font-mono text-slate-500">{d.date.slice(5)}</span>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Department Performance Scoring Table */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-200 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Award className="w-5 h-5 text-blue-600" />
            <div>
              <h3 className="text-sm font-bold text-slate-900">{t.deptLeaderboard}</h3>
              <p className="text-xs text-slate-500">
                Weighted score: 45% SLA Compliance + 30% Resolution Rate + 25% Citizen Rating
              </p>
            </div>
          </div>
          <span className="text-xs font-semibold text-slate-500 flex items-center gap-1">
            <TrendingUp className="w-4 h-4 text-emerald-600" />
            Live Accountability Index
          </span>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-slate-500 uppercase tracking-wider text-[11px]">
              <tr>
                <th className="px-5 py-3">Department</th>
                <th className="px-4 py-3">Assigned</th>
                <th className="px-4 py-3">Resolved</th>
                <th className="px-4 py-3">SLA Breached</th>
                <th className="px-4 py-3">SLA Compliance</th>
                <th className="px-4 py-3">Avg Rating</th>
                <th className="px-5 py-3 text-right">Performance Score</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {summary.departmentScores.map((dept) => (
                <tr key={dept.departmentCode} className="hover:bg-slate-50/70">
                  <td className="px-5 py-3">
                    <div className="font-bold text-slate-900">{dept.departmentName}</div>
                    <div className="text-[11px] font-mono text-slate-400">{dept.departmentCode}</div>
                  </td>
                  <td className="px-4 py-3 font-semibold">{dept.totalAssigned}</td>
                  <td className="px-4 py-3 text-emerald-700 font-semibold">{dept.resolvedCount}</td>
                  <td className="px-4 py-3 text-rose-700 font-semibold">{dept.breachedCount}</td>
                  <td className="px-4 py-3">{dept.slaComplianceRate}%</td>
                  <td className="px-4 py-3">{dept.avgCitizenRating}/5</td>
                  <td className="px-5 py-3 text-right">
                    <span
                      className={`px-2.5 py-1 rounded-full font-bold ${
                        dept.performanceScore >= 80
                          ? 'bg-emerald-50 text-emerald-700'
                          : dept.performanceScore >= 60
                            ? 'bg-amber-50 text-amber-800'
                            : 'bg-rose-50 text-rose-700'
                      }`}
                    >
                      {dept.performanceScore} / 100
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Category + Ward Distributions */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 space-y-3">
          <h3 className="text-sm font-bold text-slate-900">{t.catChartHeading}</h3>
          <div className="space-y-2.5">
            {Object.entries(summary.byCategory).map(([cat, count]) => (
              <div key={cat} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span className="font-medium text-slate-700">{cat}</span>
                  <span className="font-bold text-slate-900">{count}</span>
                </div>
                <div className="h-2 bg-slate-100 rounded-full overflow-hidden">
                  <div
                    className="h-full bg-blue-600 rounded-full"
                    style={{ width: `${Math.round((count / maxCat) * 100)}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 space-y-3">
          <h3 className="text-sm font-bold text-slate-900">{t.wardChartHeading}</h3>
          <div className="space-y-2.5">
            {Object.entries(summary.byWard).map(([ward, count]) => (
              <div key={ward} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span className="font-medium text-slate-700">{ward}</span>
                  <span className="font-bold text-slate-900">{count}</span>
                </div>
                <div className="h-2 bg-slate-100 rounded-full overflow-hidden">
                  <div
                    className="h-full bg-indigo-600 rounded-full"
                    style={{ width: `${Math.round((count / maxWard) * 100)}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* Notification Queue Stream & Open311 API Explorer */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
              <Bell className="w-4 h-4 text-amber-600" />
              {t.mqStreamHeading}
            </h3>
            <span className="text-[11px] font-mono text-emerald-700">SSE + Event Bus</span>
          </div>
          <div className="space-y-2 max-h-72 overflow-y-auto pr-1">
            {notifications.map((n) => (
              <div key={n.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-mono text-[10px] px-1.5 py-0.5 rounded bg-slate-200 text-slate-700">
                    {n.queueTopic}
                  </span>
                  <span className="text-[10px] font-semibold text-blue-700">{n.channel}</span>
                </div>
                <div className="font-bold text-slate-900 mt-1 flex items-center gap-1">
                  {n.eventType.includes('SLA') && <ShieldAlert className="w-3.5 h-3.5 text-rose-600" />}
                  {n.title}
                </div>
                <div className="text-slate-600 mt-0.5">{n.body}</div>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-slate-900 text-slate-100 rounded-2xl border border-slate-800 shadow-sm p-5 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-bold flex items-center gap-2">
              <Code2 className="w-4 h-4 text-emerald-400" />
              {t.open311Heading}
            </h3>
            <div className="flex items-center gap-1.5 text-xs">
              <button
                onClick={() => setOpen311Endpoint('requests')}
                className={`px-2.5 py-1 rounded ${
                  open311Endpoint === 'requests' ? 'bg-emerald-600 text-white' : 'bg-slate-800 text-slate-300'
                }`}
              >
                GET /requests
              </button>
              <button
                onClick={() => setOpen311Endpoint('services')}
                className={`px-2.5 py-1 rounded ${
                  open311Endpoint === 'services' ? 'bg-emerald-600 text-white' : 'bg-slate-800 text-slate-300'
                }`}
              >
                GET /services
              </button>
              <button
                disabled={postingSample}
                onClick={handleTestOpen311Post}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded bg-blue-600 hover:bg-blue-500 text-white font-semibold"
              >
                <Send className="w-3 h-3" />
                {postingSample ? 'Posting...' : 'POST Sample'}
              </button>
            </div>
          </div>
          <pre className="text-[11px] font-mono text-emerald-300 bg-slate-950 rounded-xl p-3 max-h-72 overflow-auto">
            {open311Json || 'Loading Open311 payload...'}
          </pre>
        </div>
      </div>
    </div>
  );
}

function KpiCard({
  label,
  value,
  sub,
  accent = 'text-slate-900',
  icon,
}: {
  label: string;
  value: string | number;
  sub: string;
  accent?: string;
  icon?: React.ReactNode;
}) {
  return (
    <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-4">
      <div className="flex items-center justify-between">
        <span className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">{label}</span>
        {icon}
      </div>
      <div className={`text-2xl font-extrabold mt-1 ${accent}`}>{value}</div>
      <div className="text-[11px] text-slate-500 mt-0.5">{sub}</div>
    </div>
  );
}
