import type { ComplaintStatus, Severity, SlaStatus } from '../types';
import { SLA_LABELS_MR, STATUS_LABELS_MR, type Lang } from '../utils/i18n';

export function formatRemaining(seconds: number, status: ComplaintStatus, slaPaused = false, lang: Lang = 'en'): string {
  if (status === 'RESOLVED' || status === 'CLOSED') {
    return lang === 'mr' ? 'पूर्ण झाले' : 'Completed';
  }
  if (status === 'DUPLICATE_LINKED') {
    return lang === 'mr' ? 'मूळ तक्रारीशी जोडले' : 'Merged to Master';
  }
  if (slaPaused) {
    return lang === 'mr' ? 'SLA थांबवले' : 'SLA Paused';
  }
  const abs = Math.abs(seconds);
  const hours = Math.floor(abs / 3600);
  const mins = Math.floor((abs % 3600) / 60);
  if (seconds < 0) {
    return lang === 'mr' ? `${hours}ता ${mins}मि विलंब` : `Overdue by ${hours}h ${mins}m`;
  }
  if (hours >= 24) {
    const days = Math.floor(hours / 24);
    const remH = hours % 24;
    return lang === 'mr' ? `${days}दि ${remH}ता बाकी` : `${days}d ${remH}h left`;
  }
  return lang === 'mr' ? `${hours}ता ${mins}मि बाकी` : `${hours}h ${mins}m left`;
}

export function SlaPill({
  status,
  escalationLevel,
  slaPaused = false,
  lang = 'en',
}: {
  status: SlaStatus;
  escalationLevel: number;
  slaPaused?: boolean;
  lang?: Lang;
}) {
  const styles: Record<SlaStatus, string> = {
    ON_TRACK: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    MET: 'bg-teal-50 text-teal-700 border-teal-200',
    AT_RISK: 'bg-amber-50 text-amber-800 border-amber-200',
    BREACHED: 'bg-rose-50 text-rose-700 border-rose-200',
  };
  const labelsEn: Record<SlaStatus, string> = {
    ON_TRACK: 'SLA On Track',
    MET: 'SLA Met',
    AT_RISK: 'SLA At Risk',
    BREACHED: 'SLA Breached',
  };

  if (slaPaused) {
    return (
      <span className="px-2 py-0.5 text-xs font-semibold rounded-full border bg-slate-100 text-slate-700 border-slate-300">
        {lang === 'mr' ? 'SLA थांबवले' : 'SLA Paused'}
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-1.5">
      <span className={`px-2 py-0.5 text-xs font-semibold rounded-full border ${styles[status]}`}>
        {lang === 'mr' ? SLA_LABELS_MR[status] : labelsEn[status]}
      </span>
      {escalationLevel > 0 && (
        <span className="px-2 py-0.5 text-xs font-bold rounded-full bg-rose-600 text-white">
          L{escalationLevel} {lang === 'mr' ? 'एस्कलेटेड' : 'Escalated'}
        </span>
      )}
    </span>
  );
}

export function StatusPill({ status, lang = 'en' }: { status: ComplaintStatus; lang?: Lang }) {
  const styles: Record<ComplaintStatus, string> = {
    SUBMITTED: 'bg-slate-100 text-slate-700',
    ASSIGNED: 'bg-blue-50 text-blue-700',
    IN_PROGRESS: 'bg-indigo-50 text-indigo-700',
    RESOLVED: 'bg-emerald-50 text-emerald-700',
    CLOSED: 'bg-teal-50 text-teal-800',
    REOPENED: 'bg-orange-50 text-orange-700',
    DUPLICATE_LINKED: 'bg-purple-50 text-purple-700',
  };

  return (
    <span className={`px-2.5 py-0.5 text-xs font-semibold rounded-md ${styles[status]}`}>
      {lang === 'mr' ? STATUS_LABELS_MR[status] || status : status.replace('_', ' ')}
    </span>
  );
}

export function SeverityBadge({ severity }: { severity: Severity }) {
  const styles: Record<Severity, string> = {
    LOW: 'bg-slate-100 text-slate-600',
    MEDIUM: 'bg-sky-50 text-sky-700',
    HIGH: 'bg-amber-100 text-amber-800',
    CRITICAL: 'bg-rose-100 text-rose-800',
  };
  return (
    <span className={`px-2 py-0.5 text-[11px] font-bold uppercase tracking-wide rounded ${styles[severity]}`}>
      {severity}
    </span>
  );
}
