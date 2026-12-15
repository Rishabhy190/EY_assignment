import type { ReactNode } from 'react'
import type { Today } from '../../api/types'
import { Button, Card, SignalChips, StatusBadge, TrustBadge } from '../../components/ui'
import { formatMinutes, formatTime } from '../../lib/format'
import type { TrackerState } from '../../location/useLocationTracker'

const GOOD_OUTCOMES = new Set(['CHECKED_IN', 'PRESENCE_CONFIRMED', 'WFH_STARTED', 'WFH_ACTIVE', 'DAY_ENDED', 'CHECKED_OUT'])

export function TodayCard({ today, tracker, deviceReady }: { today: Today; tracker: TrackerState; deviceReady: boolean }) {
  const tz = today.timezone
  const session = today.openSession
  const disabled = !deviceReady || tracker.busy

  const headline = session
    ? `${session.mode === 'WFO' ? 'In the office' : 'Working from home'} since ${formatTime(session.startedAt, tz)}`
    : today.firstCheckIn ? 'Checked out for now' : 'Not checked in yet'

  return (
    <Card footer={(tracker.lastResult || tracker.lastError) ? <LastResult tracker={tracker} /> : undefined}>
      <div className="flex items-start justify-between gap-4">
        <div className="min-w-0">
          <p className="text-xs font-medium text-ink-3">Today · {today.homeOfficeName}</p>
          <h2 className="mt-1 text-lg font-semibold tracking-tight text-ink">{headline}</h2>
          <p className="mt-0.5 text-[13px] text-ink-3">
            Office day starts {today.workStart.slice(0, 5)} · {today.graceMinutes} min grace
          </p>
        </div>
        <StatusBadge status={today.status} />
      </div>

      <dl className="mt-5 grid grid-cols-2 gap-x-6 gap-y-4 rounded-lg bg-subtle px-4 py-3 sm:grid-cols-4">
        <Fact label="First check-in" value={formatTime(today.firstCheckIn, tz)}
          extra={today.late ? <span className="text-xs font-medium text-red-700"><span aria-hidden>▲ </span>Late</span> : null} />
        <Fact label="Time in office" value={formatMinutes(today.workedMinutes)} />
        <Fact label="Current session" value={session ? (session.mode === 'WFO' ? 'Office' : 'Home') : 'None'}
          extra={session?.officeName ? <span className="text-xs text-ink-3">{session.officeName}</span> : null} />
        <Fact label="Last verified" value={session ? formatTime(session.lastVerifiedAt, tz) : '—'}
          extra={<TrustBadge level={session?.trustLevel} />} />
      </dl>

      <div className="mt-5 grid grid-cols-2 items-center gap-2 sm:flex sm:flex-wrap">
        <Button className="col-span-2" onClick={() => tracker.run('PRESENCE')} disabled={disabled}>
          {tracker.busy ? 'Checking…' : 'Check my location'}
        </Button>
        <Button variant="secondary" onClick={() => tracker.run('START_WFH')} disabled={disabled}>Work from home</Button>
        <Button variant="secondary" onClick={() => tracker.run('END_DAY')} disabled={disabled}>End my day</Button>
        <label className="col-span-2 flex cursor-pointer items-center gap-2 pt-1 text-[13px] text-ink-3 hover:text-ink-2 sm:ml-auto sm:pt-0">
          <input type="checkbox" className="h-3.5 w-3.5 accent-brand" checked={tracker.autoTracking}
            onChange={(e) => tracker.setAutoTracking(e.target.checked)} />
          Automatic check-in
        </label>
      </div>
    </Card>
  )
}

/** One quiet line under the card: what the last ping decided. */
function LastResult({ tracker }: { tracker: TrackerState }) {
  const r = tracker.lastResult
  const at = tracker.lastPingAt?.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
  if (tracker.lastError) {
    return <p role="alert" className="font-medium text-red-800"><span aria-hidden>! </span>{tracker.lastError}</p>
  }
  if (!r) return null
  const good = GOOD_OUTCOMES.has(r.outcome)
  return (
    <div role="status" className="flex flex-wrap items-center gap-x-2 gap-y-1">
      <span aria-hidden className={`h-1.5 w-1.5 rounded-full ${good ? 'bg-green-600' : 'bg-amber-500'}`} />
      <span className={`font-medium ${good ? 'text-ink' : 'text-amber-900'}`}>{r.message}</span>
      <TrustBadge level={r.trustLevel} />
      <SignalChips signals={r.signals} />
      {r.officeName && r.distanceM !== undefined && r.distanceM !== null
        && <span>{r.distanceM.toLocaleString()} m from {r.officeName}</span>}
      {at && <span className="tabular sm:ml-auto">Last ping {at}</span>}
    </div>
  )
}

function Fact({ label, value, extra }: { label: string; value: string; extra?: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-xs text-ink-3">{label}</dt>
      <dd className="mt-0.5 text-sm font-medium text-ink tabular">{value}</dd>
      {extra && <dd className="mt-1">{extra}</dd>}
    </div>
  )
}
