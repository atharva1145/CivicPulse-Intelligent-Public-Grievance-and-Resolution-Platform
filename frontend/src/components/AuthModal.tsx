import { useState } from 'react';
import { ShieldCheck, KeyRound, UserCheck, X } from 'lucide-react';
import { api } from '../api';
import type { AuthResponse } from '../types';
import { TRANSLATIONS, type Lang } from '../utils/i18n';

interface AuthModalProps {
  lang?: Lang;
  onClose: () => void;
  onAuthenticated: (auth: AuthResponse) => void;
}

const DEMO_ACCOUNTS = [
  { label: 'Citizen (Verified)', email: 'ananya.sharma@citizen.in', role: 'CITIZEN' },
  { label: 'Field Worker (PMC)', email: 'vikram.field@civicpulse.gov', role: 'FIELD_WORKER' },
  { label: 'Dept Officer (PMC)', email: 'officer.pwd@civicpulse.gov', role: 'OFFICER' },
  { label: 'Commissioner (Admin)', email: 'commissioner@civicpulse.gov', role: 'ADMIN' },
];

export function AuthModal({ lang = 'en', onClose, onAuthenticated }: AuthModalProps) {
  const t = TRANSLATIONS[lang];
  const [mode, setMode] = useState<'login' | 'register' | 'verify'>('login');
  const [email, setEmail] = useState('ananya.sharma@citizen.in');
  const [password, setPassword] = useState('Civic@123');
  const [fullName, setFullName] = useState('');
  const [phone, setPhone] = useState('');
  const [govId, setGovId] = useState('');
  const [wardZone, setWardZone] = useState('Ward-01 Shivajinagar-Deccan');
  const [otpCode, setOtpCode] = useState('');
  const [otpHint, setOtpHint] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function handleLogin(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = await api.login(email, password);
      onAuthenticated(res);
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Login failed');
    } finally {
      setLoading(false);
    }
  }

  async function handleDemoLogin(demoEmail: string) {
    setError(null);
    setLoading(true);
    try {
      const res = await api.login(demoEmail, 'Civic@123');
      onAuthenticated(res);
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Demo login failed');
    } finally {
      setLoading(false);
    }
  }

  async function handleRegister(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = await api.register({
        fullName,
        email,
        phone,
        password,
        governmentIdNumber: govId,
        wardZone,
      });
      setOtpHint(res.simulatedOtpHint);
      setOtpCode(res.simulatedOtpHint || '');
      onAuthenticated(res);
      setMode('verify');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Registration failed');
    } finally {
      setLoading(false);
    }
  }

  async function handleVerify(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = await api.verifyIdentity(email, govId, otpCode);
      onAuthenticated(res);
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Verification failed');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full overflow-hidden border border-slate-200">
        <div className="bg-slate-900 text-white px-6 py-4 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <ShieldCheck className="w-5 h-5 text-emerald-400" />
            <h2 className="font-semibold text-base">{t.authHeader}</h2>
          </div>
          <button onClick={onClose} className="text-slate-400 hover:text-white">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="flex border-b border-slate-200 text-sm font-medium">
          <button
            onClick={() => { setMode('login'); setError(null); }}
            className={`flex-1 py-2.5 ${mode === 'login' ? 'text-blue-700 border-b-2 border-blue-600 bg-blue-50/40' : 'text-slate-500'}`}
          >
            {t.signInTab}
          </button>
          <button
            onClick={() => { setMode('register'); setError(null); setEmail(''); setPassword(''); }}
            className={`flex-1 py-2.5 ${mode === 'register' ? 'text-blue-700 border-b-2 border-blue-600 bg-blue-50/40' : 'text-slate-500'}`}
          >
            {t.registerTab}
          </button>
          <button
            onClick={() => { setMode('verify'); setError(null); }}
            className={`flex-1 py-2.5 ${mode === 'verify' ? 'text-blue-700 border-b-2 border-blue-600 bg-blue-50/40' : 'text-slate-500'}`}
          >
            {t.verifyTab}
          </button>
        </div>

        <div className="p-6 space-y-4">
          {error && (
            <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 font-medium">
              {error}
            </div>
          )}

          {mode === 'login' && (
            <>
              <form onSubmit={handleLogin} className="space-y-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">{t.emailLabel}</label>
                  <input
                    type="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm focus:ring-2 focus:ring-blue-500 outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">{t.passwordLabel}</label>
                  <input
                    type="password"
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm focus:ring-2 focus:ring-blue-500 outline-none"
                  />
                </div>
                <button
                  disabled={loading}
                  type="submit"
                  className="w-full py-2.5 bg-blue-600 hover:bg-blue-700 text-white rounded-lg text-sm font-semibold flex items-center justify-center gap-2"
                >
                  <KeyRound className="w-4 h-4" />
                  {loading ? 'Signing in...' : t.signInTab}
                </button>
              </form>

              <div className="pt-3 border-t border-slate-200">
                <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400 mb-2">
                  {t.quickDemoTitle}
                </p>
                <div className="grid grid-cols-2 gap-2">
                  {DEMO_ACCOUNTS.map((acc) => (
                    <button
                      key={acc.email}
                      type="button"
                      onClick={() => handleDemoLogin(acc.email)}
                      className="text-left px-2.5 py-2 rounded-lg border border-slate-200 hover:border-blue-400 hover:bg-blue-50/50 transition"
                    >
                      <div className="text-xs font-semibold text-slate-800">{acc.label}</div>
                      <div className="text-[10px] text-slate-500 truncate">{acc.email}</div>
                    </button>
                  ))}
                </div>
              </div>
            </>
          )}

          {mode === 'register' && (
            <form onSubmit={handleRegister} className="space-y-3">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">{t.fullNameLabel}</label>
                  <input
                    required
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    placeholder="Priya Deshmukh"
                    className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">{t.phoneLabel}</label>
                  <input
                    value={phone}
                    onChange={(e) => setPhone(e.target.value)}
                    placeholder="+91-98220-00000"
                    className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">{t.emailLabel}</label>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="priya@example.in"
                  className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">{t.govIdLabel}</label>
                  <input
                    required
                    value={govId}
                    onChange={(e) => setGovId(e.target.value)}
                    placeholder="12-digit or Voter ID"
                    className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">{t.wardLabel}</label>
                  <select
                    value={wardZone}
                    onChange={(e) => setWardZone(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm bg-white"
                  >
                    <option>Ward-01 Shivajinagar-Deccan</option>
                    <option>Ward-04 Kothrud-Warje</option>
                    <option>Ward-05 Baner-Aundh</option>
                    <option>Ward-07 Viman Nagar-Kharadi</option>
                    <option>Ward-08 Swargate-Katraj</option>
                    <option>Ward-11 Hadapsar-Mundhwa</option>
                  </select>
                </div>
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">{t.passwordLabel} (min 6)</label>
                <input
                  type="password"
                  required
                  minLength={6}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                />
              </div>
              <button
                disabled={loading}
                type="submit"
                className="w-full py-2.5 bg-emerald-600 hover:bg-emerald-700 text-white rounded-lg text-sm font-semibold"
              >
                {loading ? 'Creating Account...' : 'Register & Send Verification OTP'}
              </button>
            </form>
          )}

          {mode === 'verify' && (
            <form onSubmit={handleVerify} className="space-y-3">
              {otpHint && (
                <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-xs text-emerald-800">
                  Simulated SMS/Identity OTP generated: <span className="font-mono font-bold">{otpHint}</span>
                </div>
              )}
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">{t.emailLabel}</label>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">{t.govIdLabel}</label>
                <input
                  value={govId}
                  onChange={(e) => setGovId(e.target.value)}
                  placeholder="Enter ID if not set during registration"
                  className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">{t.otpLabel}</label>
                <input
                  required
                  value={otpCode}
                  onChange={(e) => setOtpCode(e.target.value)}
                  placeholder="Enter 6-digit OTP"
                  className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm font-mono"
                />
              </div>
              <button
                disabled={loading}
                type="submit"
                className="w-full py-2.5 bg-blue-600 hover:bg-blue-700 text-white rounded-lg text-sm font-semibold flex items-center justify-center gap-2"
              >
                <UserCheck className="w-4 h-4" />
                {loading ? 'Verifying...' : t.completeVerification}
              </button>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}
