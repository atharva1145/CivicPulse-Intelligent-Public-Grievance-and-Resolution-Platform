import type {
  AuthResponse,
  CategorySuggestionResponse,
  ComplaintDetailResponse,
  ComplaintResponse,
  DashboardSummaryDto,
  Department,
  DuplicateCheckResponse,
  NotificationMessage,
  Role,
  UserSummary,
} from './types';

const API_BASE = '/api';

export function getStoredToken(): string | null {
  return localStorage.getItem('civicpulse_token');
}

export function setStoredToken(token: string | null) {
  if (token) {
    localStorage.setItem('civicpulse_token', token);
  } else {
    localStorage.removeItem('civicpulse_token');
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = getStoredToken();
  const headers = new Headers(options.headers || {});
  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (!(options.body instanceof FormData) && options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  if (!res.ok) {
    let msg = `Request failed (${res.status})`;
    try {
      const err = await res.json();
      if (err?.message) msg = err.message;
    } catch {
      // ignore parse failure
    }
    throw new Error(msg);
  }

  return res.json() as Promise<T>;
}

export const api = {
  // Auth & Verification
  register: (payload: {
    fullName: string;
    email: string;
    phone: string;
    password: string;
    governmentIdNumber: string;
    wardZone: string;
  }) => request<AuthResponse>('/auth/register', { method: 'POST', body: JSON.stringify(payload) }),

  login: (email: string, password: string) =>
    request<AuthResponse>('/auth/login', { method: 'POST', body: JSON.stringify({ email, password }) }),

  verifyIdentity: (email: string, governmentIdNumber: string, otpCode: string) =>
    request<AuthResponse>('/auth/verify-identity', {
      method: 'POST',
      body: JSON.stringify({ email, governmentIdNumber, otpCode }),
    }),

  requestOtp: (email: string) =>
    request<{ email: string; simulatedOtpHint: string }>('/auth/request-otp', {
      method: 'POST',
      body: JSON.stringify({ email }),
    }),

  me: () => request<UserSummary>('/auth/me'),

  listStaff: (role: Role) => request<UserSummary[]>(`/auth/staff?role=${role}`),

  // Complaints
  listComplaints: (params?: { category?: string; status?: string; wardZone?: string; citizenId?: number; fieldWorkerId?: number }) => {
    const q = new URLSearchParams();
    if (params?.category) q.set('category', params.category);
    if (params?.status) q.set('status', params.status);
    if (params?.wardZone) q.set('wardZone', params.wardZone);
    if (params?.citizenId) q.set('citizenId', String(params.citizenId));
    if (params?.fieldWorkerId) q.set('fieldWorkerId', String(params.fieldWorkerId));
    const qs = q.toString();
    return request<ComplaintResponse[]>(`/complaints${qs ? `?${qs}` : ''}`);
  },

  getComplaintDetail: (id: number) => request<ComplaintDetailResponse>(`/complaints/${id}`),

  suggestCategory: (payload: { title: string; description: string }) =>
    request<CategorySuggestionResponse>('/complaints/suggest-category', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  checkDuplicates: (payload: {
    title: string;
    description: string;
    category: string;
    latitude: number;
    longitude: number;
  }) => request<DuplicateCheckResponse>('/complaints/check-duplicates', { method: 'POST', body: JSON.stringify(payload) }),

  checkDuplicatesMultipart: (formData: FormData) =>
    request<DuplicateCheckResponse>('/complaints/check-duplicates', { method: 'POST', body: formData }),

  submitComplaint: (formData: FormData) =>
    request<ComplaintResponse>('/complaints', { method: 'POST', body: formData }),

  upvoteComplaint: (id: number) =>
    request<ComplaintResponse>(`/complaints/${id}/upvote`, { method: 'POST' }),

  assignComplaint: (id: number, payload: { departmentCode?: string; officerId?: number; fieldWorkerId?: number; note?: string }) =>
    request<ComplaintResponse>(`/complaints/${id}/assign`, { method: 'POST', body: JSON.stringify(payload) }),

  startFieldWork: (id: number, payload: { checkInLat?: number; checkInLng?: number; note?: string }) =>
    request<ComplaintResponse>(`/complaints/${id}/start`, { method: 'POST', body: JSON.stringify(payload) }),

  resolveComplaint: (id: number, formData: FormData) =>
    request<ComplaintResponse>(`/complaints/${id}/resolve`, { method: 'POST', body: formData }),

  submitFeedback: (id: number, payload: { rating: number; comment: string; reopen: boolean }) =>
    request<ComplaintResponse>(`/complaints/${id}/feedback`, { method: 'POST', body: JSON.stringify(payload) }),

  // Departments, SLA, Geocoding, Analytics, Open311
  listDepartments: () => request<Department[]>('/departments'),

  evaluateSla: () => request<{ evaluated: boolean; transitionsTriggered: number }>('/sla/evaluate', { method: 'POST' }),

  forceEscalate: (id: number) => request<ComplaintResponse>(`/sla/escalate/${id}`, { method: 'POST' }),

  pauseSla: (id: number, reason: string) =>
    request<ComplaintResponse>(`/sla/pause/${id}`, { method: 'POST', body: JSON.stringify({ reason }) }),

  resumeSla: (id: number) => request<ComplaintResponse>(`/sla/resume/${id}`, { method: 'POST' }),

  reverseGeocode: (lat: number, lon: number) =>
    request<{ latitude: number; longitude: number; address: string; wardZone: string; source: string }>(
      `/geocoding/reverse?lat=${lat}&lon=${lon}`
    ),

  searchAddress: (q: string) =>
    request<{ displayName: string; latitude: number; longitude: number; wardZone: string }[]>(
      `/geocoding/search?q=${encodeURIComponent(q)}`
    ),

  analyticsSummary: () => request<DashboardSummaryDto>('/analytics/summary'),

  exportCsvUrl: () => `${API_BASE}/analytics/export.csv`,

  notifications: (userId?: number) =>
    request<NotificationMessage[]>(`/notifications${userId ? `?userId=${userId}` : ''}`),

  open311Services: () => request<Record<string, unknown>[]>('/open311/v2/services.json'),

  open311Requests: () => request<Record<string, unknown>[]>('/open311/v2/requests.json'),

  open311CreateRequest: (payload: {
    service_code: string;
    lat: number;
    long: number;
    address_string: string;
    description: string;
    title?: string;
    severity?: string;
    email?: string;
  }) =>
    request<Record<string, unknown>[]>('/open311/v2/requests.json', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};
