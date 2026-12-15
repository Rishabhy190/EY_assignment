// Single source of truth for how statuses and trust levels look.
// Day statuses are categories (series colours, fixed order); trust/severity are states (status colours).

export const DAY_STATUS = {
  WFO: { label: 'In office', color: 'var(--color-series-1)', badge: 'bg-blue-50 text-blue-800 ring-blue-200' },
  WFH: { label: 'Working from home', color: 'var(--color-series-2)', badge: 'bg-orange-50 text-orange-800 ring-orange-200' },
  PENDING_REVIEW: { label: 'Pending review', color: 'var(--color-series-3)', badge: 'bg-emerald-50 text-emerald-800 ring-emerald-200' },
  ABSENT: { label: 'Absent', color: 'var(--color-absent)', badge: 'bg-gray-100 text-gray-700 ring-gray-200' },
  NOT_STARTED: { label: 'Not started', color: '#c2c2c2', badge: 'bg-gray-50 text-gray-700 ring-gray-200' },
  NOT_CHECKED_IN: { label: 'Not checked in', color: '#c2c2c2', badge: 'bg-gray-50 text-gray-700 ring-gray-200' },
  NO_RECORD: { label: 'No record', color: '#c2c2c2', badge: 'bg-gray-50 text-gray-700 ring-gray-200' },
} as const

export type DayStatusKey = keyof typeof DAY_STATUS

export function dayStatus(status: string) {
  return DAY_STATUS[(status in DAY_STATUS ? status : 'NO_RECORD') as DayStatusKey]
}

/** Trust level -> status colour + icon + label (never colour alone). */
export const TRUST = {
  HIGH: { label: 'Verified', icon: '✓', badge: 'bg-green-50 text-green-800 ring-green-200' },
  MEDIUM: { label: 'Verified (weaker evidence)', icon: '◐', badge: 'bg-yellow-50 text-yellow-900 ring-yellow-300' },
  LOW: { label: 'Needs review', icon: '!', badge: 'bg-red-50 text-red-800 ring-red-200' },
} as const

export const SEVERITY = {
  HIGH: { label: 'High', icon: '▲', badge: 'bg-red-50 text-red-800 ring-red-200' },
  MEDIUM: { label: 'Medium', icon: '●', badge: 'bg-orange-50 text-orange-900 ring-orange-200' },
} as const

export const SIGNAL_LABELS: Record<string, string> = {
  NETWORK_MISMATCH: 'Network mismatch',
  VPN_NETWORK: 'Corporate VPN',
  IMPOSSIBLE_TRAVEL: 'Impossible travel',
  SHARED_DEVICE: 'Shared device',
  CLOCK_SKEW: 'Clock skew',
  SUSPICIOUS_ACCURACY: 'Suspicious accuracy',
  STATIC_COORDINATES: 'Repeated coordinates',
}

/**
 * Chart series colours as hex (SVG presentation attributes cannot read CSS variables).
 * Slots 1-3 of the reference palette (the three that pass every pairing), plus a neutral for absence.
 * The colour follows the status, never its rank.
 */
export const SERIES_HEX = {
  WFO: '#257de0',
  WFH: '#f47230',
  PENDING_REVIEW: '#00b894',
  ABSENT: '#737373', // neutral: validated all-pairs against slots 1-3 (CVD and normal vision)
} as const

export const CHART = {
  grid: '#e8e8e8',
  axis: '#6b6b6b',
  surface: '#ffffff',
  target: '#3d3d3d',
} as const
