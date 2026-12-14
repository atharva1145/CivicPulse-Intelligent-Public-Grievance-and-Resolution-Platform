import { useState } from 'react';
import {
  AlertTriangle,
  Camera,
  CheckCircle2,
  Compass,
  MapPin,
  Search,
  Send,
  ShieldAlert,
  Sparkles,
  ThumbsUp,
  Wand2,
} from 'lucide-react';
import { api } from '../api';
import {
  CATEGORY_OPTIONS,
  type CategorySuggestionResponse,
  type ComplaintCategory,
  type ComplaintResponse,
  type DuplicateCandidate,
  type Severity,
  type UserSummary,
} from '../types';
import { extractGpsFromImage } from '../utils/exif';
import { CATEGORY_LABELS_MR, TRANSLATIONS, type Lang } from '../utils/i18n';
import { CivicMap } from './CivicMap';

interface ReportGrievanceViewProps {
  user: UserSummary | null;
  lang: Lang;
  onOpenAuth: () => void;
  onSubmitted: (complaint: ComplaintResponse) => void;
}

export function ReportGrievanceView({ user, lang, onOpenAuth, onSubmitted }: ReportGrievanceViewProps) {
  const t = TRANSLATIONS[lang];
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState<ComplaintCategory>('POTHOLE');
  const [severity, setSeverity] = useState<Severity>('HIGH');
  const [latitude, setLatitude] = useState(18.5227);
  const [longitude, setLongitude] = useState(73.8416);
  const [address, setAddress] = useState('Fergusson College Road, Shivajinagar, Pune');
  const [wardZone, setWardZone] = useState('Ward-01 Shivajinagar-Deccan');
  const [searchQuery, setSearchQuery] = useState('');
  const [searchResults, setSearchResults] = useState<
    { displayName: string; latitude: number; longitude: number; wardZone: string }[]
  >([]);
  const [photo, setPhoto] = useState<File | null>(null);
  const [photoPreview, setPhotoPreview] = useState<string | null>(null);
  const [exifNotice, setExifNotice] = useState<string | null>(null);
  const [suggestion, setSuggestion] = useState<CategorySuggestionResponse | null>(null);
  const [duplicates, setDuplicates] = useState<DuplicateCandidate[]>([]);
  const [checkedDuplicates, setCheckedDuplicates] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const needsOtpVerification = Boolean(user && user.role === 'CITIZEN' && user.verificationStatus !== 'VERIFIED');

  async function handleSelectMapLocation(lat: number, lng: number) {
    setLatitude(lat);
    setLongitude(lng);
    try {
      const geo = await api.reverseGeocode(lat, lng);
      setAddress(geo.address);
      setWardZone(geo.wardZone);
    } catch {
      // keep existing coordinates
    }
    await runDuplicateCheck(title, description, category, lat, lng, photo);
  }

  async function handleSearchAddress() {
    if (!searchQuery.trim()) return;
    try {
      const res = await api.searchAddress(searchQuery);
      setSearchResults(res);
    } catch {
      setSearchResults([]);
    }
  }

  function handleUseGps() {
    if (!navigator.geolocation) {
      setError('Geolocation is not supported in this browser.');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        handleSelectMapLocation(
          Number(pos.coords.latitude.toFixed(6)),
          Number(pos.coords.longitude.toFixed(6))
        );
      },
      () => setError('Unable to read GPS location; click directly on the OpenStreetMap instead.')
    );
  }

  async function runAutoClassify(tVal = title, dVal = description) {
    if (!tVal.trim() && !dVal.trim()) return;
    try {
      const res = await api.suggestCategory({ title: tVal, description: dVal });
      setSuggestion(res);
    } catch {
      // ignore transient error
    }
  }

  async function runDuplicateCheck(
    tVal = title,
    dVal = description,
    cat = category,
    lat = latitude,
    lng = longitude,
    file: File | null = photo
  ) {
    try {
      let res;
      if (file) {
        const fd = new FormData();
        fd.append('title', tVal || 'civic issue');
        fd.append('description', dVal || '');
        fd.append('category', cat);
        fd.append('latitude', String(lat));
        fd.append('longitude', String(lng));
        fd.append('photo', file);
        res = await api.checkDuplicatesMultipart(fd);
      } else {
        res = await api.checkDuplicates({
          title: tVal || 'civic issue',
          description: dVal || '',
          category: cat,
          latitude: lat,
          longitude: lng,
        });
      }
      setDuplicates(res.candidates);
      setCheckedDuplicates(true);
    } catch {
      // ignore transient duplicate check error
    }
  }

  async function handleFileChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0] || null;
    setPhoto(file);
    setExifNotice(null);
    if (file) {
      const reader = new FileReader();
      reader.onload = () => setPhotoPreview(String(reader.result));
      reader.readAsDataURL(file);

      const exifCoords = await extractGpsFromImage(file);
      if (exifCoords) {
        setExifNotice(`EXIF GPS detected in photo (${exifCoords.lat}, ${exifCoords.lng}) — map pinned automatically.`);
        await handleSelectMapLocation(exifCoords.lat, exifCoords.lng);
      } else {
        await runDuplicateCheck(title, description, category, latitude, longitude, file);
      }
    } else {
      setPhotoPreview(null);
    }
  }

  async function submitTicket(linkDuplicateToId?: number) {
    if (!user) {
      onOpenAuth();
      return;
    }
    if (needsOtpVerification) {
      setError(t.verifyRequiredBanner);
      onOpenAuth();
      return;
    }
    setError(null);
    setSuccessMsg(null);
    setSubmitting(true);
    try {
      const fd = new FormData();
      fd.append('title', title);
      fd.append('description', description);
      fd.append('category', category);
      fd.append('severity', severity);
      fd.append('latitude', String(latitude));
      fd.append('longitude', String(longitude));
      fd.append('address', address);
      fd.append('wardZone', wardZone);
      if (linkDuplicateToId) {
        fd.append('linkDuplicateToId', String(linkDuplicateToId));
      }
      if (photo) {
        fd.append('photo', photo);
      }
      const created = await api.submitComplaint(fd);
      setSuccessMsg(
        linkDuplicateToId
          ? `Co-signed existing ticket! Reference ${created.serviceRequestId} linked to master grievance.`
          : `Grievance ${created.serviceRequestId} registered and auto-routed to ${created.departmentName || 'PMC Desk'}.`
      );
      setTitle('');
      setDescription('');
      setPhoto(null);
      setPhotoPreview(null);
      setExifNotice(null);
      setSuggestion(null);
      setDuplicates([]);
      setCheckedDuplicates(false);
      onSubmitted(created);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Submission failed');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      <div className="lg:col-span-7 bg-white rounded-2xl border border-slate-200 shadow-sm p-6 space-y-5">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold text-slate-900">{t.reportHeading}</h2>
            <p className="text-xs text-slate-500 mt-0.5">{t.reportSub}</p>
          </div>
          {!user ? (
            <button
              onClick={onOpenAuth}
              className="px-3 py-1.5 rounded-lg bg-amber-50 border border-amber-200 text-amber-800 text-xs font-semibold hover:bg-amber-100 shrink-0"
            >
              {t.signInBtn}
            </button>
          ) : (
            <span
              className={`px-2.5 py-1 rounded-full text-xs font-semibold shrink-0 border ${
                user.verificationStatus === 'VERIFIED'
                  ? 'bg-emerald-50 border-emerald-200 text-emerald-700'
                  : 'bg-amber-50 border-amber-200 text-amber-800'
              }`}
            >
              {user.verificationStatus === 'VERIFIED' ? 'Verified Citizen' : 'Pending OTP Verification'}
            </span>
          )}
        </div>

        {needsOtpVerification && (
          <div className="p-3 rounded-xl bg-amber-50 border border-amber-300 flex items-center justify-between gap-3 text-xs text-amber-900">
            <span className="flex items-center gap-2 font-medium">
              <ShieldAlert className="w-4 h-4 text-amber-600 shrink-0" />
              {t.verifyRequiredBanner}
            </span>
            <button
              type="button"
              onClick={onOpenAuth}
              className="px-3 py-1.5 rounded-lg bg-amber-600 hover:bg-amber-700 text-white font-semibold shrink-0"
            >
              {t.completeVerification}
            </button>
          </div>
        )}

        {error && (
          <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs font-medium text-rose-700">
            {error}
          </div>
        )}
        {successMsg && (
          <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-xs font-medium text-emerald-800 flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 shrink-0" />
            <span>{successMsg}</span>
          </div>
        )}
        {exifNotice && (
          <div className="p-3 rounded-lg bg-blue-50 border border-blue-200 text-xs font-medium text-blue-800">
            {exifNotice}
          </div>
        )}

        <form
          onSubmit={(e) => {
            e.preventDefault();
            submitTicket();
          }}
          className="space-y-4"
        >
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">{t.issueCategory}</label>
              <select
                value={category}
                onChange={(e) => {
                  const next = e.target.value as ComplaintCategory;
                  setCategory(next);
                  runDuplicateCheck(title, description, next, latitude, longitude, photo);
                }}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
              >
                {CATEGORY_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {lang === 'mr' ? CATEGORY_LABELS_MR[opt.value] : opt.label} (SLA {opt.slaHours}h)
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">{t.severityLevel}</label>
              <select
                value={severity}
                onChange={(e) => setSeverity(e.target.value as Severity)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
              >
                <option value="LOW">Low (Routine)</option>
                <option value="MEDIUM">Medium (Standard)</option>
                <option value="HIGH">High (Safety Hazard)</option>
                <option value="CRITICAL">Critical (Emergency)</option>
              </select>
            </div>
          </div>

          <div>
            <div className="flex items-center justify-between mb-1">
              <label className="text-xs font-semibold text-slate-700">{t.headline}</label>
              <button
                type="button"
                onClick={() => runAutoClassify()}
                className="inline-flex items-center gap-1 text-[11px] font-semibold text-blue-700 hover:text-blue-800"
              >
                <Wand2 className="w-3 h-3" />
                {t.autoSuggestBtn}
              </button>
            </div>
            <input
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              onBlur={() => {
                runAutoClassify();
                runDuplicateCheck();
              }}
              placeholder="e.g., Deep pothole on FC Road near Fergusson Gate"
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm focus:ring-2 focus:ring-blue-500 outline-none"
            />
          </div>

          {suggestion && (
            <div className="p-2.5 rounded-xl bg-sky-50 border border-sky-200 flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="text-sky-900">
                <span className="font-bold">AI Suggestion:</span> {suggestion.categoryDisplayName} /{' '}
                <span className="font-semibold">{suggestion.suggestedSeverity}</span> (
                {Math.round(suggestion.confidence * 100)}% confidence
                {suggestion.matchedKeywords ? ` • matched: ${suggestion.matchedKeywords}` : ''})
              </span>
              {suggestion.suggestedCategory !== category && (
                <button
                  type="button"
                  onClick={() => {
                    setCategory(suggestion.suggestedCategory);
                    setSeverity(suggestion.suggestedSeverity);
                    runDuplicateCheck(title, description, suggestion.suggestedCategory, latitude, longitude, photo);
                  }}
                  className="px-2.5 py-1 rounded-lg bg-sky-600 hover:bg-sky-700 text-white font-semibold"
                >
                  Apply
                </button>
              )}
            </div>
          )}

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">{t.description}</label>
            <textarea
              required
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              onBlur={() => {
                runAutoClassify();
                runDuplicateCheck();
              }}
              placeholder="Describe exact landmark, hazard level, and duration..."
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm focus:ring-2 focus:ring-blue-500 outline-none"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-slate-700 mb-1">{t.addressLabel}</label>
              <input
                required
                value={address}
                onChange={(e) => setAddress(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">{t.wardLabel}</label>
              <input
                value={wardZone}
                onChange={(e) => setWardZone(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm bg-slate-50"
              />
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
            <label className="inline-flex items-center gap-2 px-3 py-2 rounded-lg border border-slate-300 hover:bg-slate-50 cursor-pointer text-xs font-semibold text-slate-700">
              <Camera className="w-4 h-4 text-blue-600" />
              <span>{photo ? photo.name : t.attachPhoto}</span>
              <input type="file" accept="image/*" onChange={handleFileChange} className="hidden" />
            </label>

            <button
              type="button"
              onClick={() => runDuplicateCheck()}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg bg-indigo-50 text-indigo-700 hover:bg-indigo-100 text-xs font-semibold"
            >
              <Sparkles className="w-4 h-4" />
              {t.scanDuplicates}
            </button>
          </div>

          {photoPreview && (
            <div className="rounded-xl overflow-hidden border border-slate-200 max-h-44">
              <img src={photoPreview} alt="Upload preview" className="w-full h-44 object-cover" />
            </div>
          )}

          {checkedDuplicates && duplicates.length > 0 && (
            <div className="p-4 rounded-xl bg-amber-50 border border-amber-300 space-y-3">
              <div className="flex items-center gap-2 text-amber-900 font-bold text-xs">
                <AlertTriangle className="w-4 h-4 text-amber-600" />
                Potential Duplicate Grievances Detected Nearby ({duplicates.length})
              </div>
              <p className="text-xs text-amber-800">
                To prevent duplicate department dispatch, you can co-sign an active grievance below instead of opening a new ticket:
              </p>
              <div className="space-y-2">
                {duplicates.map((cand) => (
                  <div
                    key={cand.complaintId}
                    className="bg-white rounded-lg p-3 border border-amber-200 flex items-center justify-between gap-3"
                  >
                    <div className="min-w-0">
                      <div className="text-xs font-bold text-slate-900 truncate flex items-center gap-1.5">
                        <span>{cand.serviceRequestId} — {cand.title}</span>
                        {cand.exactPhotoMatch && (
                          <span className="px-1.5 py-0.5 rounded bg-purple-100 text-purple-800 text-[10px] font-bold">
                            Photo Match
                          </span>
                        )}
                      </div>
                      <div className="text-[11px] text-slate-500 mt-0.5">
                        {cand.distanceMeters}m away &bull; Match {(cand.combinedScore * 100).toFixed(0)}% &bull;{' '}
                        {cand.upvoteCount} supporters
                      </div>
                    </div>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => submitTicket(cand.complaintId)}
                      className="shrink-0 inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold"
                    >
                      <ThumbsUp className="w-3.5 h-3.5" />
                      Link &amp; Upvote
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}

          <button
            disabled={submitting}
            type="submit"
            className="w-full py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-semibold text-sm flex items-center justify-center gap-2 shadow-sm"
          >
            <Send className="w-4 h-4" />
            {submitting ? 'Submitting & Auto-Routing...' : t.submitBtn}
          </button>
        </form>
      </div>

      <div className="lg:col-span-5 space-y-4">
        <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-bold text-slate-900 flex items-center gap-1.5">
              <MapPin className="w-4 h-4 text-blue-600" />
              OpenStreetMap Location Picker
            </h3>
            <button
              type="button"
              onClick={handleUseGps}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-semibold"
            >
              <Compass className="w-3.5 h-3.5" />
              Use GPS
            </button>
          </div>

          <div className="flex gap-2">
            <input
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && (e.preventDefault(), handleSearchAddress())}
              placeholder="Search Pune landmark via OSM Nominatim..."
              className="flex-1 px-3 py-1.5 rounded-lg border border-slate-300 text-xs"
            />
            <button
              type="button"
              onClick={handleSearchAddress}
              className="px-3 py-1.5 rounded-lg bg-slate-900 text-white text-xs font-semibold flex items-center gap-1"
            >
              <Search className="w-3.5 h-3.5" />
              Find
            </button>
          </div>

          {searchResults.length > 0 && (
            <div className="max-h-32 overflow-y-auto border border-slate-200 rounded-lg divide-y divide-slate-100">
              {searchResults.map((item, idx) => (
                <button
                  key={idx}
                  type="button"
                  onClick={() => {
                    setLatitude(item.latitude);
                    setLongitude(item.longitude);
                    setAddress(item.displayName);
                    setWardZone(item.wardZone);
                    setSearchResults([]);
                    runDuplicateCheck(title, description, category, item.latitude, item.longitude, photo);
                  }}
                  className="w-full text-left px-3 py-2 text-xs hover:bg-blue-50 text-slate-700"
                >
                  {item.displayName}
                </button>
              ))}
            </div>
          )}

          <CivicMap
            pickerMode
            selectedLat={latitude}
            selectedLng={longitude}
            heightClass="h-[340px]"
            onSelectLocation={handleSelectMapLocation}
          />

          <div className="grid grid-cols-2 gap-2 text-xs text-slate-600 bg-slate-50 p-2.5 rounded-lg border border-slate-200">
            <div>
              <span className="font-semibold">Lat:</span> {latitude.toFixed(6)}
            </div>
            <div>
              <span className="font-semibold">Lng:</span> {longitude.toFixed(6)}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
