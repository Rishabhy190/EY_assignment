// Response types mirroring the backend DTOs (see Swagger UI at /swagger-ui.html).

export type Role = 'EMPLOYEE' | 'MANAGER' | 'LEADERSHIP'
export type TrustLevel = 'HIGH' | 'MEDIUM' | 'LOW'
export type DayStatus = 'WFO' | 'WFH' | 'PENDING_REVIEW' | 'ABSENT'
export type PingAction = 'PRESENCE' | 'START_WFH' | 'END_DAY'

export interface UserSummary {
  id: string
  fullName: string
  email: string
  role: Role
}

export interface TokenResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: UserSummary
}

export interface TeamRef {
  id: string
  name: string
}

export interface Me {
  id: string
  email: string
  fullName: string
  role: Role
  team?: TeamRef
  homeOffice: { id: string; name: string; timezone: string }
  managedTeams: TeamRef[]
}

export interface Office {
  id: string
  name: string
  latitude: number
  longitude: number
  radiusM: number
  timezone: string
  workStart: string
  capacity: number
}

export interface Device {
  id: string
  userId: string
  userName?: string
  label: string
  status: 'ACTIVE' | 'PENDING_APPROVAL' | 'REJECTED' | 'REVOKED'
  sharedInstallation: boolean
  createdAt: string
}

export interface SessionView {
  id: string
  mode: 'WFO' | 'WFH'
  officeName?: string
  startedAt: string
  lastVerifiedAt: string
  endedAt?: string
  trustLevel?: TrustLevel
  reviewStatus: 'NOT_REQUIRED' | 'PENDING' | 'APPROVED' | 'REJECTED'
}

export interface Today {
  date: string
  status: DayStatus | 'NOT_STARTED'
  firstCheckIn?: string
  workedMinutes?: number
  late: boolean
  homeOfficeName: string
  timezone: string
  workStart: string
  graceMinutes: number
  openSession?: SessionView
  sessions: SessionView[]
}

export interface PingResult {
  outcome: string
  message: string
  trustLevel?: TrustLevel
  signals?: string[]
  todayStatus: string
  officeName?: string
  distanceM?: number
}

export interface AttendanceEvent {
  occurredAt: string
  type: string
  officeName?: string
  distanceM?: number
  network?: 'OFFICE_LAN' | 'VPN' | 'OTHER'
  trustLevel?: TrustLevel
  riskSignals: string[]
  detail?: string
}

export interface Totals {
  recordedDays: number
  wfoDays: number
  wfhDays: number
  absentDays: number
  pendingDays: number
  lateDays: number
  wfoPct: number
  avgWfoHours?: number
  policyTargetPct: number
  meetsPolicy: boolean
}

export interface DayRecord {
  date: string
  status: DayStatus
  firstCheckIn?: string
  lastCheckOut?: string
  workedMinutes?: number
  late: boolean
  officeName?: string
}

export interface History {
  userId: string
  name: string
  from: string
  to: string
  totals: Totals
  days: DayRecord[]
}

export interface MemberToday {
  userId: string
  name: string
  status: DayStatus | 'NOT_CHECKED_IN' | 'NO_RECORD'
  firstCheckIn?: string
  workedMinutes?: number
  late: boolean
  officeName?: string
}

export interface TeamSummary {
  teamId: string
  teamName: string
  date: string
  members: number
  wfo: number
  wfh: number
  pendingReview: number
  absent: number
  notCheckedIn: number
  late: number
  openIntegrityAlerts: number
  memberStatuses: MemberToday[]
}

export interface MemberRow {
  userId: string
  name: string
  homeOffice: string
  totals: Totals
}

export interface TeamMembers {
  teamId: string
  from: string
  to: string
  members: MemberRow[]
}

export interface TrendPoint {
  date: string
  wfo: number
  wfh: number
  pendingReview: number
  absent: number
}

export interface OutlierFlag {
  rule: string
  severity: 'MEDIUM' | 'HIGH'
  observed: string
  threshold: string
  reason: string
}

export interface MemberOutliers {
  userId: string
  name: string
  highestSeverity: 'MEDIUM' | 'HIGH'
  flags: OutlierFlag[]
}

export interface TeamOutliers {
  teamId: string
  from: string
  to: string
  membersEvaluated: number
  outliers: MemberOutliers[]
}

export interface IntegrityAlert {
  id: string
  userId: string
  userName: string
  createdAt: string
  signals: string[]
  reasons: string[]
  status: 'OPEN' | 'APPROVED' | 'REJECTED'
  resolvedByName?: string
  resolvedAt?: string
  resolutionNote?: string
}

export interface OrgOverview {
  from: string
  to: string
  employees: number
  teams: number
  wfoPct: number
  wfhPct: number
  absencePct: number
  latePct: number
  policyCompliancePct: number
  policyTargetPct: number
  openIntegrityAlerts: number
}

export interface WeeklyTrendPoint {
  weekStart: string
  wfoPct: number
  wfhPct: number
  absentPct: number
}

export interface TeamComparison {
  teamId: string
  teamName: string
  managerName?: string
  members: number
  wfoPct: number
  policyCompliancePct: number
  latePct: number
  absencePct: number
  outliers: number
  openIntegrityAlerts: number
}

export interface OfficeUtilisation {
  officeId: string
  officeName: string
  capacity: number
  todayHeadcount: number
  avgDailyHeadcount: number
  peakHeadcount: number
  avgUtilisationPct: number
}

export interface Scenario {
  id: string
  title: string
  description: string
  expectedOutcome: string
  latitude: number
  longitude: number
  accuracyM: number
  clientIp: string
  networkLabel: string
}
