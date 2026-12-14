// Formatting helpers. Times are shown in the viewer's office time zone when one is known.

export function formatTime(iso?: string, timeZone?: string) {
  if (!iso) return '—'
  return new Date(iso).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', timeZone })
}

export function formatDateTime(iso?: string, timeZone?: string) {
  if (!iso) return '—'
  return new Date(iso).toLocaleString('en-IN', {
    day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit', timeZone,
  })
}

export function formatDay(isoDate: string) {
  return new Date(`${isoDate}T00:00:00`).toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' })
}

export function shortDay(isoDate: string) {
  return new Date(`${isoDate}T00:00:00`).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' })
}

export function formatMinutes(minutes?: number) {
  if (minutes === undefined || minutes === null) return '—'
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return h > 0 ? `${h}h ${m.toString().padStart(2, '0')}m` : `${m}m`
}

export function pct(value?: number) {
  return value === undefined || value === null ? '—' : `${Math.round(value)}%`
}

export function humanise(code: string) {
  return code.toLowerCase().replace(/_/g, ' ').replace(/^\w/, (c) => c.toUpperCase())
}
