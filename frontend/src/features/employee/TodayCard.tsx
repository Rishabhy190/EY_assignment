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

  return (
    <Card title="Today" subtitle={`${today.homeOfficeName} · office day starts ${today.workStart.slice(0, 5)} (${today.graceMinutes} min grace)`}
      action={<StatusBadge status={today.status} />}>
      <dl className="grid grid-cols-2 gap-4 text-sm sm:grid-cols-4">
        <Fact label="First check-in" value={formatTime(today.firstCheckIn, tz)}
          extra={today.late ? <span className="text-xs font-medium text-red-700">▲ Late</span> : null} />
        <Fact label="Time in office" value={formatMinutes(today.workedMinutes)} />
        <Fact label="Current session" value={session ? `${session.mode === 'WFO' ? 'Office' : 'Home'} since ${formatTime(session.startedAt, tz)}` : 'None'}
          extra={session?.officeName ? <span className="text-xs text-ink-2">{session.officeName}</span> : null} />
        <Fact label="Last verified" value={session ? formatTime(session.lastVerifiedAt, tz) : '—'}
          extra={<TrustBadge level={session?.trustLevel} />} />
      </dl>

      <div className="mt-5 flex flex-wrap items-center gap-2">
        <Button onClick={() => tracker.run('PRESENCE')} disabled={disabled}>
          {tracker.busy ? 'Checking…' : 'Check my location'}
        </Button>
        <Button variant="secondary" onClick={() => tracker.run('START_WFH')} disabled={disabled}>Start working from home</Button>
        <Button variant="secondary" onClick={() => tracker.run('END_DAY')} disabled={disabled}>End my day</Button>
        <label className="ml-auto flex items-center gap-2 text-sm text-ink-2">
          <input type="checkbox" className="h-4 w-4 accent-brand" checked={tracker.autoTracking}
            onChange={(e) => tracker.setAutoTracking(e.target.checked)} />
          Automatic check-in while open
        </label>
      </div>

      {tracker.lastResult && (
        <div role="status" className={`mt-4 rounded-lg border px-3 py-2.5 text-sm ${GOOD_OUTCOMES.has(tracker.lastResult.outcome)
          ? 'border-hairline bg-gray-50' : 'border-yellow-300 bg-yellow-50'}`}>
          <p className="flex flex-wrap items-center gap-2 font-medium">
            {tracker.lastResult.message}
            <TrustBadge level={tracker.lastResult.trustLevel} />
          </p>
          <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-ink-2">
            {tracker.lastResult.officeName && tracker.lastResult.distanceM !== undefined && tracker.lastResult.distanceM !== null
              && <span>{tracker.lastResult.distanceM.toLocaleString()} m from {tracker.lastResult.officeName}</span>}
            <SignalChips signals={tracker.lastResult.signals} />
          </div>
        </div>
      )}
      {tracker.lastError && <p role="alert" className="mt-4 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800">{tracker.lastError}</p>}
      {tracker.lastPingAt && <p className="mt-2 text-xs text-ink-2">Last ping {tracker.lastPingAt.toLocaleTimeString()}</p>}
    </Card>
  )
}

function Fact({ label, value, extra }: { label: string; value: string; extra?: ReactNode }) {
  return (
    <div>
      <dt className="text-xs text-ink-2">{label}</dt>
      <dd className="mt-0.5 font-medium tabular">{value}</dd>
      {extra && <dd className="mt-1">{extra}</dd>}
    </div>
  )
}
