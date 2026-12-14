// One function per backend endpoint, grouped by feature.
import { api } from './client'
import type {
  AttendanceEvent, Device, History, IntegrityAlert, Me, Office, OfficeUtilisation, OrgOverview, PingResult,
  Scenario, TeamComparison, TeamMembers, TeamOutliers, TeamSummary, Today, TokenResponse, TrendPoint,
  WeeklyTrendPoint,
} from './types'

export const authApi = {
  login: (email: string, password: string) =>
    api<TokenResponse>('/auth/login', { method: 'POST', json: { email, password } }),
  logout: () => api<void>('/auth/logout', { method: 'POST' }),
}

export const profileApi = {
  me: () => api<Me>('/me'),
  offices: () => api<Office[]>('/offices'),
}

export const deviceApi = {
  register: (publicKey: string, installationId: string, label: string) =>
    api<Device>('/devices', { method: 'POST', json: { publicKey, installationId, label } }),
  mine: () => api<Device[]>('/devices/me'),
  pendingForTeam: (teamId: string) => api<Device[]>(`/teams/${teamId}/devices/pending`),
  approve: (id: string, note?: string) => api<Device>(`/devices/${id}/approve`, { method: 'POST', json: { note } }),
  reject: (id: string, note?: string) => api<Device>(`/devices/${id}/reject`, { method: 'POST', json: { note } }),
}

export const attendanceApi = {
  challenge: () => api<{ nonce: string; expiresAt: string }>('/attendance/challenge', { method: 'POST' }),
  ping: (rawBody: string, signature: string) =>
    api<PingResult>('/attendance/ping', { method: 'POST', rawBody, headers: { 'X-Device-Signature': signature } }),
  today: () => api<Today>('/attendance/me/today'),
  history: () => api<History>('/attendance/me/history'),
  events: () => api<AttendanceEvent[]>('/attendance/me/events'),
}

export const managerApi = {
  summary: (teamId: string) => api<TeamSummary>(`/teams/${teamId}/summary`),
  members: (teamId: string) => api<TeamMembers>(`/teams/${teamId}/members`),
  memberHistory: (teamId: string, userId: string) => api<History>(`/teams/${teamId}/members/${userId}/history`),
  trend: (teamId: string, days = 30) => api<TrendPoint[]>(`/teams/${teamId}/trend?days=${days}`),
  outliers: (teamId: string) => api<TeamOutliers>(`/teams/${teamId}/outliers`),
  alerts: (teamId: string) => api<IntegrityAlert[]>(`/teams/${teamId}/integrity-alerts`),
  resolveAlert: (id: string, decision: 'APPROVE' | 'REJECT', note: string) =>
    api<IntegrityAlert>(`/integrity-alerts/${id}/resolve`, { method: 'POST', json: { decision, note } }),
}

export const leadershipApi = {
  overview: () => api<OrgOverview>('/analytics/org/overview'),
  trend: (weeks = 12) => api<WeeklyTrendPoint[]>(`/analytics/org/trend?weeks=${weeks}`),
  teams: () => api<TeamComparison[]>('/analytics/org/teams'),
  offices: () => api<OfficeUtilisation[]>('/analytics/org/offices'),
}

export const demoApi = {
  scenarios: () => api<Scenario[]>('/demo/scenarios'),
  resetMyDay: () => api<void>('/demo/reset-my-day', { method: 'POST' }),
}
