import { useEffect, useState } from 'react';
import {
  Camera,
  CheckCircle2,
  Clock,
  MapPin,
  PauseCircle,
  Play,
  PlayCircle,
  RefreshCw,
  ShieldAlert,
  Star,
  ThumbsUp,
  UserCog,
  X,
} from 'lucide-react';
import { api } from '../api';
import type {
  ComplaintDetailResponse,
  Department,
  UserSummary,
} from '../types';
import { CATEGORY_LABELS_MR, TRANSLATIONS, type Lang } from '../utils/i18n';
import { enqueueOfflineFieldCheckIn } from '../utils/offlineQueue';
import { formatRemaining, SeverityBadge, SlaPill, StatusPill } from './SlaBadge';

interface ComplaintDetailModalProps {
  complaintId: number;
  lang?: Lang;
  user: UserSummary | null;
  departments: Department[];
  fieldWorkers: UserSummary[];
  officers: UserSummary[];
  onClose: () => void;
  onUpdated: () => void;
}

export function ComplaintDetailModal({
  complaintId,
  lang = 'en',
  user,
  departments,
  fieldWorkers,
  officers,
  onClose,
  onUpdated,
}: ComplaintDetailModalProps) {
  const t = TRANSLATIONS[lang];
  const [detail, setDetail] = useState<ComplaintDetailResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [infoMsg, setInfoMsg] = useState<string | null>(null);

  // Field worker resolve state
  const [resolutionNotes, setResolutionNotes] = useState('');
  const [evidencePhoto, setEvidencePhoto] = useState<File | null>(null);
  const [comparePercent, setComparePercent] = useState(50);

  // Officer assignment & SLA pause state
  const [deptCode, setDeptCode] = useState('');
  const [officerId, setOfficerId] = useState<string>('');
  const [workerId, setWorkerId] = useState<string>('');
  const [assignNote, setAssignNote] = useState('');
  const [pauseReason, setPauseReason] = useState('');

  // Citizen feedback state
  const [rating, setRating] = useState(5);
  const [feedbackComment, setFeedbackComment] = useState('');

  async function loadDetail() {
    setLoading(true);
    try {
      const res = await api.getComplaintDetail(complaintId);
      setDetail(res);
      setDeptCode(res.complaint.departmentCode || '');
      setOfficerId(res.complaint.assignedOfficerId ? String(res.complaint.assignedOfficerId) : '');
      setWorkerId(res.complaint.assignedFieldWorkerId ? String(res.complaint.assignedFieldWorkerId) : '');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load complaint');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadDetail();
  }, [complaintId]);

  async function handleAction(fn: () => Promise<unknown>) {
    setError(null);
    setInfoMsg(null);
    try {
      await fn();
      await loadDetail();
      onUpdated();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Action failed');
    }
  }

  async function handleFieldCheckIn() {
    if (!c) return;
    setError(null);
    setInfoMsg(null);
    if (!navigator.onLine) {
      enqueueOfflineFieldCheckIn({
        complaintId: c.id,
        checkInLat: c.latitude,
        checkInLng: c.longitude,
        note: 'Field engineer arrived at location and began repairs.',
      });
      setInfoMsg('Offline: Field check-in queued locally and will auto-sync when connection returns.');
      return;
    }
    await handleAction(() =>
      api.startFieldWork(c.id, {
        checkInLat: c.latitude,
        checkInLng: c.longitude,
        note: 'Field engineer arrived at location and began repairs.',
      })
    );
  }

  const c = detail?.complaint;
  const isStaff = user && (user.role === 'OFFICER' || user.role === 'ADMIN');
  const isFieldStaff = user && (user.role === 'FIELD_WORKER' || user.role === 'OFFICER' || user.role === 'ADMIN');
  const isOwnerCitizen = user && c && (user.id === c.citizenId || user.role === 'ADMIN');

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-2xl max-w-4xl w-full max-h-[90vh] flex flex-col overflow-hidden border border-slate-200">
        <div className="bg-slate-900 text-white px-6 py-4 flex items-center justify-between">
          <div>
            <div className="text-xs text-slate-400 font-mono">
              {c
                ? `${c.serviceRequestId} • ${
                    lang === 'mr' ? CATEGORY_LABELS_MR[c.category] || c.categoryDisplayName : c.categoryDisplayName
                  }`
                : 'Loading grievance...'}
            </div>
            <h2 className="font-bold text-base mt-0.5">{c?.title || 'Grievance Details'}</h2>
          </div>
          <button onClick={onClose} className="text-slate-400 hover:text-white">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="overflow-y-auto p-6 space-y-6">
          {error && (
            <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs font-semibold text-rose-700">
              {error}
            </div>
          )}
          {infoMsg && (
            <div className="p-3 rounded-lg bg-blue-50 border border-blue-200 text-xs font-semibold text-blue-800">
              {infoMsg}
            </div>
          )}

          {loading || !c ? (
            <div className="py-12 text-center text-sm text-slate-500">Loading grievance details...</div>
          ) : (
            <>
              <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-slate-200">
                <div className="flex flex-wrap items-center gap-2">
                  <StatusPill status={c.status} lang={lang} />
                  <SeverityBadge severity={c.severity} />
                  <SlaPill
                    status={c.slaStatus}
                    escalationLevel={c.escalationLevel}
                    slaPaused={c.slaPaused}
                    lang={lang}
                  />
                </div>
                <div className="flex items-center gap-3">
                  <span className="inline-flex items-center gap-1 text-xs font-semibold text-slate-600">
                    <Clock className="w-4 h-4 text-slate-400" />
                    {formatRemaining(c.secondsRemaining, c.status, c.slaPaused, lang)}
                  </span>
                  {user && (
                    <button
                      onClick={() => handleAction(() => api.upvoteComplaint(c.id))}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-blue-50 hover:text-blue-700 text-xs font-semibold text-slate-700"
                    >
                      <ThumbsUp className="w-3.5 h-3.5" />
                      Support ({c.upvoteCount})
                    </button>
                  )}
                </div>
              </div>

              {c.slaPaused && (
                <div className="p-3 rounded-xl bg-slate-100 border border-slate-300 text-xs text-slate-700 flex items-center gap-2">
                  <PauseCircle className="w-4 h-4 text-slate-600 shrink-0" />
                  <span>
                    <strong>{t.slaPausedBanner}:</strong> {c.slaPauseReason || 'External clearance pending'}
                  </span>
                </div>
              )}

              <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                <div className="space-y-4">
                  <div>
                    <h3 className="text-xs font-bold uppercase tracking-wider text-slate-400 mb-1">
                      {t.descriptionTitle}
                    </h3>
                    <p className="text-sm text-slate-700 leading-relaxed">{c.description}</p>
                  </div>

                  <div className="bg-slate-50 rounded-xl p-4 border border-slate-200 space-y-2 text-xs">
                    <div className="flex items-start gap-2">
                      <MapPin className="w-4 h-4 text-blue-600 shrink-0 mt-0.5" />
                      <div>
                        <div className="font-semibold text-slate-800">{c.address}</div>
                        <div className="text-slate-500">
                          {c.wardZone} &bull; ({c.latitude.toFixed(5)}, {c.longitude.toFixed(5)})
                        </div>
                      </div>
                    </div>
                    <div className="grid grid-cols-2 gap-2 pt-2 border-t border-slate-200">
                      <div>
                        <span className="text-slate-400 block">{t.departmentLabel}</span>
                        <span className="font-semibold text-slate-800">{c.departmentName || 'Unassigned'}</span>
                      </div>
                      <div>
                        <span className="text-slate-400 block">{t.fieldWorkerLabel}</span>
                        <span className="font-semibold text-slate-800">{c.assignedFieldWorkerName || 'Pending'}</span>
                      </div>
                      <div>
                        <span className="text-slate-400 block">{t.dutyOfficerLabel}</span>
                        <span className="font-semibold text-slate-800">{c.assignedOfficerName || 'Pending'}</span>
                      </div>
                      <div>
                        <span className="text-slate-400 block">{t.reportedByLabel}</span>
                        <span className="font-semibold text-slate-800">
                          {c.citizenName} {c.citizenVerified ? '✓' : ''}
                        </span>
                      </div>
                    </div>
                  </div>

                  {c.imageUrl && c.resolutionImageUrl ? (
                    <div className="rounded-xl overflow-hidden border border-slate-200 bg-slate-50">
                      <div className="px-3 py-1.5 bg-slate-100 border-b border-slate-200 flex items-center justify-between text-[11px] font-semibold text-slate-700">
                        <span>Before vs. After Resolution Slider</span>
                        <span className="font-mono text-slate-500">After {comparePercent}%</span>
                      </div>
                      <div className="relative h-48 w-full select-none overflow-hidden">
                        <img src={c.imageUrl} alt="Before repair" className="absolute inset-0 w-full h-full object-cover" />
                        <div
                          className="absolute inset-0 overflow-hidden"
                          style={{ clipPath: `inset(0 ${100 - comparePercent}% 0 0)` }}
                        >
                          <img src={c.resolutionImageUrl} alt="After resolution" className="w-full h-full object-cover" />
                        </div>
                        <div
                          className="absolute top-0 bottom-0 w-0.5 bg-white shadow"
                          style={{ left: `${comparePercent}%` }}
                        />
                        <span className="absolute bottom-2 left-2 px-2 py-0.5 rounded bg-emerald-700/85 text-white text-[10px] font-bold">
                          AFTER
                        </span>
                        <span className="absolute bottom-2 right-2 px-2 py-0.5 rounded bg-slate-900/80 text-white text-[10px] font-bold">
                          BEFORE
                        </span>
                      </div>
                      <div className="px-3 py-2 bg-white">
                        <input
                          type="range"
                          min={0}
                          max={100}
                          value={comparePercent}
                          onChange={(e) => setComparePercent(Number(e.target.value))}
                          className="w-full accent-blue-600 cursor-pointer"
                        />
                      </div>
                    </div>
                  ) : (
                    (c.imageUrl || c.resolutionImageUrl) && (
                      <div className="grid grid-cols-2 gap-3">
                        {c.imageUrl && (
                          <div className="rounded-xl overflow-hidden border border-slate-200">
                            <div className="px-2.5 py-1 bg-slate-100 text-[11px] font-semibold text-slate-600">
                              Reported Photo
                            </div>
                            <img src={c.imageUrl} alt="Reported issue" className="w-full h-36 object-cover" />
                          </div>
                        )}
                        {c.resolutionImageUrl && (
                          <div className="rounded-xl overflow-hidden border border-emerald-200">
                            <div className="px-2.5 py-1 bg-emerald-50 text-[11px] font-semibold text-emerald-700">
                              Resolution Evidence
                            </div>
                            <img src={c.resolutionImageUrl} alt="Resolution proof" className="w-full h-36 object-cover" />
                          </div>
                        )}
                      </div>
                    )
                  )}

                  {c.resolutionNotes && (
                    <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-xs">
                      <div className="font-bold text-emerald-900 mb-1">Field Resolution Report</div>
                      <p className="text-emerald-800">{c.resolutionNotes}</p>
                    </div>
                  )}

                  {c.citizenRating && (
                    <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-xs">
                      <div className="font-bold text-amber-900 flex items-center gap-1">
                        Citizen Rating: {c.citizenRating}/5
                        <Star className="w-3.5 h-3.5 fill-amber-500 text-amber-500" />
                      </div>
                      {c.citizenFeedback && <p className="text-amber-800 mt-1">{c.citizenFeedback}</p>}
                    </div>
                  )}
                </div>

                <div className="space-y-4">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-slate-400">
                    {t.timelineTitle}
                  </h3>
                  <div className="space-y-3 max-h-60 overflow-y-auto pr-1">
                    {detail.timeline.map((ev) => (
                      <div key={ev.id} className="relative pl-5 border-l-2 border-slate-200 pb-1">
                        <span className="absolute -left-[5px] top-1.5 w-2 h-2 rounded-full bg-blue-600" />
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-xs font-bold text-slate-800">{ev.eventType.replace('_', ' ')}</span>
                          <span className="text-[10px] text-slate-400">
                            {new Date(ev.createdAt).toLocaleString()}
                          </span>
                        </div>
                        <p className="text-xs text-slate-600 mt-0.5">{ev.message}</p>
                        <div className="text-[10px] text-slate-400 mt-0.5">
                          {ev.actorName} ({ev.actorRole})
                        </div>
                      </div>
                    ))}
                  </div>

                  {/* Field Worker Controls */}
                  {isFieldStaff && c.status !== 'CLOSED' && c.status !== 'DUPLICATE_LINKED' && (
                    <div className="p-4 rounded-xl bg-indigo-50/70 border border-indigo-200 space-y-3">
                      <div className="text-xs font-bold text-indigo-900">{t.fieldActionsTitle}</div>
                      {c.status !== 'IN_PROGRESS' && c.status !== 'RESOLVED' && (
                        <button
                          onClick={handleFieldCheckIn}
                          className="w-full py-2 rounded-lg bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-semibold flex items-center justify-center gap-1.5"
                        >
                          <Play className="w-3.5 h-3.5" />
                          {t.startWorkBtn}
                        </button>
                      )}

                      {c.status !== 'RESOLVED' && (
                        <div className="space-y-2">
                          <textarea
                            rows={2}
                            value={resolutionNotes}
                            onChange={(e) => setResolutionNotes(e.target.value)}
                            placeholder="Enter field completion notes & material used..."
                            className="w-full px-3 py-2 rounded-lg border border-indigo-200 bg-white text-xs"
                          />
                          <div className="flex items-center justify-between gap-2">
                            <label className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-white border border-indigo-200 text-xs font-semibold text-indigo-800 cursor-pointer">
                              <Camera className="w-3.5 h-3.5" />
                              <span>{evidencePhoto ? evidencePhoto.name : 'Upload Proof Photo'}</span>
                              <input
                                type="file"
                                accept="image/*"
                                onChange={(e) => setEvidencePhoto(e.target.files?.[0] || null)}
                                className="hidden"
                              />
                            </label>
                            <button
                              disabled={!resolutionNotes.trim()}
                              onClick={() =>
                                handleAction(() => {
                                  const fd = new FormData();
                                  fd.append('resolutionNotes', resolutionNotes);
                                  fd.append('checkInLat', String(c.latitude));
                                  fd.append('checkInLng', String(c.longitude));
                                  if (evidencePhoto) fd.append('evidencePhoto', evidencePhoto);
                                  return api.resolveComplaint(c.id, fd);
                                })
                              }
                              className="px-3 py-1.5 rounded-lg bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white text-xs font-semibold flex items-center gap-1"
                            >
                              <CheckCircle2 className="w-3.5 h-3.5" />
                              {t.markResolvedBtn}
                            </button>
                          </div>
                        </div>
                      )}
                    </div>
                  )}

                  {/* Officer / Admin Override, Escalation & SLA Pause */}
                  {isStaff && c.status !== 'CLOSED' && (
                    <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-2.5">
                      <div className="flex items-center justify-between">
                        <span className="text-xs font-bold text-slate-800 flex items-center gap-1.5">
                          <UserCog className="w-4 h-4 text-blue-600" />
                          {t.officerTriageTitle}
                        </span>
                        <button
                          onClick={() => handleAction(() => api.forceEscalate(c.id))}
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-rose-100 hover:bg-rose-200 text-rose-800 text-[11px] font-bold"
                        >
                          <ShieldAlert className="w-3 h-3" />
                          {t.escalateTierBtn}
                        </button>
                      </div>
                      <div className="grid grid-cols-2 gap-2">
                        <select
                          value={deptCode}
                          onChange={(e) => setDeptCode(e.target.value)}
                          className="px-2 py-1.5 rounded border border-slate-300 text-xs bg-white"
                        >
                          {departments.map((d) => (
                            <option key={d.code} value={d.code}>
                              {d.name}
                            </option>
                          ))}
                        </select>
                        <select
                          value={workerId}
                          onChange={(e) => setWorkerId(e.target.value)}
                          className="px-2 py-1.5 rounded border border-slate-300 text-xs bg-white"
                        >
                          <option value="">-- Field Worker --</option>
                          {fieldWorkers.map((w) => (
                            <option key={w.id} value={w.id}>
                              {w.fullName} ({w.activeTaskCount} active)
                            </option>
                          ))}
                        </select>
                      </div>
                      <div className="flex gap-2">
                        <input
                          value={assignNote}
                          onChange={(e) => setAssignNote(e.target.value)}
                          placeholder="Reassignment reason..."
                          className="flex-1 px-2.5 py-1.5 rounded border border-slate-300 text-xs bg-white"
                        />
                        <button
                          onClick={() =>
                            handleAction(() =>
                              api.assignComplaint(c.id, {
                                departmentCode: deptCode || undefined,
                                officerId: officerId ? Number(officerId) : undefined,
                                fieldWorkerId: workerId ? Number(workerId) : undefined,
                                note: assignNote,
                              })
                            )
                          }
                          className="px-3 py-1.5 rounded bg-slate-900 text-white text-xs font-semibold"
                        >
                          Reassign
                        </button>
                      </div>

                      {/* SLA Pause / Resume */}
                      <div className="pt-2 border-t border-slate-200 flex gap-2 items-center">
                        {c.slaPaused ? (
                          <button
                            onClick={() => handleAction(() => api.resumeSla(c.id))}
                            className="w-full py-1.5 rounded bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-semibold inline-flex items-center justify-center gap-1"
                          >
                            <PlayCircle className="w-3.5 h-3.5" />
                            {t.resumeSlaBtn}
                          </button>
                        ) : (
                          <>
                            <input
                              value={pauseReason}
                              onChange={(e) => setPauseReason(e.target.value)}
                              placeholder="Pause reason (e.g., Traffic NOC pending)..."
                              className="flex-1 px-2.5 py-1.5 rounded border border-slate-300 text-xs bg-white"
                            />
                            <button
                              onClick={() => handleAction(() => api.pauseSla(c.id, pauseReason))}
                              className="px-3 py-1.5 rounded bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold inline-flex items-center gap-1 shrink-0"
                            >
                              <PauseCircle className="w-3.5 h-3.5" />
                              {t.pauseSlaBtn}
                            </button>
                          </>
                        )}
                      </div>
                    </div>
                  )}

                  {/* Citizen Feedback & Reopen */}
                  {isOwnerCitizen && c.status === 'RESOLVED' && (
                    <div className="p-4 rounded-xl bg-amber-50 border border-amber-200 space-y-2.5">
                      <div className="text-xs font-bold text-amber-900">{t.feedbackTitle}</div>
                      <div className="flex items-center gap-1.5">
                        {[1, 2, 3, 4, 5].map((n) => (
                          <button
                            key={n}
                            type="button"
                            onClick={() => setRating(n)}
                            className={`p-1 rounded ${n <= rating ? 'text-amber-500' : 'text-slate-300'}`}
                          >
                            <Star className="w-5 h-5 fill-current" />
                          </button>
                        ))}
                        <span className="text-xs font-semibold text-amber-800 ml-1">{rating}/5</span>
                      </div>
                      <input
                        value={feedbackComment}
                        onChange={(e) => setFeedbackComment(e.target.value)}
                        placeholder="Share feedback on repair quality..."
                        className="w-full px-3 py-1.5 rounded-lg border border-amber-200 bg-white text-xs"
                      />
                      <div className="flex gap-2">
                        <button
                          onClick={() =>
                            handleAction(() =>
                              api.submitFeedback(c.id, { rating, comment: feedbackComment, reopen: false })
                            )
                          }
                          className="flex-1 py-1.5 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-semibold"
                        >
                          {t.confirmCloseBtn}
                        </button>
                        <button
                          onClick={() =>
                            handleAction(() =>
                              api.submitFeedback(c.id, { rating, comment: feedbackComment, reopen: true })
                            )
                          }
                          className="px-3 py-1.5 rounded-lg bg-orange-600 hover:bg-orange-700 text-white text-xs font-semibold inline-flex items-center gap-1"
                        >
                          <RefreshCw className="w-3.5 h-3.5" />
                          {t.reopenBtn}
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
