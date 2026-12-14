export type Role = 'CITIZEN' | 'OFFICER' | 'FIELD_WORKER' | 'ADMIN';
export type VerificationStatus = 'UNVERIFIED' | 'PENDING_OTP' | 'VERIFIED';

export type ComplaintCategory =
  | 'POTHOLE'
  | 'WATER_LEAKAGE'
  | 'GARBAGE'
  | 'STREETLIGHT'
  | 'DRAINAGE'
  | 'TRAFFIC_SIGNAL'
  | 'PARK_MAINTENANCE'
  | 'ILLEGAL_DUMPING';

export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type ComplaintStatus =
  | 'SUBMITTED'
  | 'ASSIGNED'
  | 'IN_PROGRESS'
  | 'RESOLVED'
  | 'CLOSED'
  | 'REOPENED'
  | 'DUPLICATE_LINKED';
export type SlaStatus = 'ON_TRACK' | 'AT_RISK' | 'BREACHED' | 'MET';

export interface UserSummary {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  role: Role;
  verificationStatus: VerificationStatus;
  maskedGovId: string | null;
  wardZone: string | null;
  departmentCode: string | null;
  departmentName: string | null;
  activeTaskCount: number;
}

export interface AuthResponse {
  token: string;
  user: UserSummary;
  simulatedOtpHint: string | null;
}

export interface DuplicateCandidate {
  complaintId: number;
  serviceRequestId: string;
  title: string;
  address: string;
  category: ComplaintCategory;
  status: ComplaintStatus;
  distanceMeters: number;
  textSimilarity: number;
  combinedScore: number;
  upvoteCount: number;
  exactPhotoMatch: boolean;
}

export interface DuplicateCheckResponse {
  potentialDuplicateFound: boolean;
  candidates: DuplicateCandidate[];
}

export interface CategorySuggestionResponse {
  suggestedCategory: ComplaintCategory;
  categoryDisplayName: string;
  suggestedSeverity: Severity;
  confidence: number;
  matchedKeywords: string;
}

export interface ComplaintResponse {
  id: number;
  serviceRequestId: string;
  title: string;
  description: string;
  category: ComplaintCategory;
  categoryDisplayName: string;
  severity: Severity;
  status: ComplaintStatus;
  latitude: number;
  longitude: number;
  address: string;
  wardZone: string;
  imageUrl: string | null;
  citizenId: number | null;
  citizenName: string | null;
  citizenVerified: boolean;
  departmentCode: string | null;
  departmentName: string | null;
  assignedOfficerId: number | null;
  assignedOfficerName: string | null;
  assignedFieldWorkerId: number | null;
  assignedFieldWorkerName: string | null;
  masterComplaintId: number | null;
  masterServiceRequestId: string | null;
  upvoteCount: number;
  duplicateCount: number;
  slaDeadline: string;
  slaStatus: SlaStatus;
  secondsRemaining: number;
  escalationLevel: number;
  slaPaused: boolean;
  slaPauseReason: string | null;
  slaPausedAt: string | null;
  escalatedAt: string | null;
  assignedAt: string | null;
  startedAt: string | null;
  resolvedAt: string | null;
  resolutionNotes: string | null;
  resolutionImageUrl: string | null;
  citizenRating: number | null;
  citizenFeedback: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface TimelineEventDto {
  id: number;
  eventType: string;
  actorName: string;
  actorRole: string;
  message: string;
  createdAt: string;
}

export interface ComplaintDetailResponse {
  complaint: ComplaintResponse;
  timeline: TimelineEventDto[];
}

export interface Department {
  id: number;
  code: string;
  name: string;
  description: string;
  contactEmail: string;
  slaBaseHours: number;
  serviceZones: string;
  headOfficerName: string;
}

export interface DailyTrendPoint {
  date: string;
  submittedCount: number;
  resolvedCount: number;
  breachedCount: number;
}

export interface DepartmentScoreDto {
  departmentCode: string;
  departmentName: string;
  totalAssigned: number;
  resolvedCount: number;
  breachedCount: number;
  slaComplianceRate: number;
  avgResolutionHours: number;
  avgCitizenRating: number;
  performanceScore: number;
}

export interface DashboardSummaryDto {
  totalComplaints: number;
  openComplaints: number;
  resolvedComplaints: number;
  escalatedComplaints: number;
  breachedSlaCount: number;
  atRiskSlaCount: number;
  duplicatesPrevented: number;
  overallSlaComplianceRate: number;
  avgResolutionHours: number;
  avgCitizenRating: number;
  byCategory: Record<string, number>;
  byStatus: Record<string, number>;
  byWard: Record<string, number>;
  departmentScores: DepartmentScoreDto[];
  dailyTrends: DailyTrendPoint[];
}

export interface NotificationMessage {
  id: number;
  recipientUserId: number | null;
  recipientEmail: string | null;
  channel: string;
  eventType: string;
  queueTopic: string;
  title: string;
  body: string;
  complaintId: number | null;
  readFlag: boolean;
  createdAt: string;
}

export const CATEGORY_OPTIONS: { value: ComplaintCategory; label: string; slaHours: number }[] = [
  { value: 'POTHOLE', label: 'Pothole & Road Damage', slaHours: 48 },
  { value: 'WATER_LEAKAGE', label: 'Water Leakage & Supply', slaHours: 24 },
  { value: 'GARBAGE', label: 'Garbage Accumulation', slaHours: 18 },
  { value: 'STREETLIGHT', label: 'Broken Streetlight', slaHours: 36 },
  { value: 'DRAINAGE', label: 'Waterlogging & Drainage', slaHours: 24 },
  { value: 'TRAFFIC_SIGNAL', label: 'Traffic Signal Fault', slaHours: 12 },
  { value: 'PARK_MAINTENANCE', label: 'Park & Public Space', slaHours: 72 },
  { value: 'ILLEGAL_DUMPING', label: 'Illegal Dumping & Debris', slaHours: 36 },
];
