import { useQuery } from '@tanstack/react-query'
import { attendanceApi } from '../../api/endpoints'
import type { AttendanceEvent, Today } from '../../api/types'
import { useAuth } from '../../auth/AuthProvider'
import { AttendanceCalendar, HistoryStats } from '../../components/AttendanceHistory'
import { Card, EmptyState, ErrorNote, PageHeader, SignalChips, Spinner, TABLE, TrustBadge } from '../../components/ui'
import { ensureDevice } from '../../device/deviceKey'
import { formatDateTime, formatDay, humanise } from '../../lib/format'
import { useLocationTracker } from '../../location/useLocationTracker'
import { useSimulator } from '../simulator/SimulatorContext'
import { SimulatorPanel } from '../simulator/SimulatorPanel'
import { DeviceNotice } from './DeviceNotice'
import { TodayCard } from './TodayCard'

export function EmployeePage() {
  const { user } = useAuth()
  const device = useQuery({
    queryKey: ['me', 'device', user?.id],
    queryFn: () => ensureDevice(user!.id),
    enabled: !!user,
    staleTime: Infinity,
    // Pick up a manager's approval without a reload.
    refetchInterval: (query) => query.state.data?.device.status === 'PENDING_APPROVAL' ? 30_000 : false,
    retry: false,
  })
  const today = useQuery({ queryKey: ['me', 'today'], queryFn: attendanceApi.today, refetchInterval: 60_000 })
  const history = useQuery({ queryKey: ['me', 'history'], queryFn: attendanceApi.history })
  const events = useQuery({ queryKey: ['me', 'events'], queryFn: attendanceApi.events })
  const tracker = useLocationTracker(device.data)
  const { demoMode } = useSimulator()
  const main = demoMode ? 'lg:col-span-2' : 'lg:col-span-3'

  return (
    <div className="space-y-6">
      <PageHeader title="My attendance" meta={today.data ? formatDay(today.data.date) : undefined}
        subtitle="Check-in happens automatically while this app is open. Your exact location is never stored." />

      <DeviceNotice query={device} />

      {/* Phone: Today, simulator, then history. Desktop: history under Today, simulator in a sticky right rail. */}
      <div className="grid gap-6 lg:grid-cols-3 lg:grid-rows-[auto_1fr]">
        <div className={`min-w-0 ${main}`}>
          {today.isPending ? <Spinner /> : today.isError ? <ErrorNote error={today.error} /> : (
            <TodayCard today={today.data as Today} tracker={tracker} deviceReady={device.data?.device.status === 'ACTIVE'} />
          )}
        </div>

        {demoMode && (
          <aside className="min-w-0 lg:col-start-3 lg:row-span-2 lg:row-start-1">
            <div className="lg:sticky lg:top-20">
              <SimulatorPanel onReset={tracker.clear} />
            </div>
          </aside>
        )}

        <div className={`min-w-0 space-y-6 ${main}`}>
          {history.data && <HistoryStats history={history.data} />}
          {history.data && <AttendanceCalendar history={history.data} timeZone={today.data?.timezone} />}
          {history.isError && <ErrorNote error={history.error} />}

          <Card flush title="What the system recorded" subtitle="Every ping and the decision made about it"
            action={events.data?.length ? <span className="text-xs text-ink-3 tabular">{events.data.length} {events.data.length === 1 ? 'event' : 'events'}</span> : undefined}>
            {events.data?.length ? <EventsTable events={events.data} timeZone={today.data?.timezone} />
              : <EmptyState>No pings recorded yet.</EmptyState>}
          </Card>
        </div>
      </div>
    </div>
  )
}

function EventsTable({ events, timeZone }: { events: AttendanceEvent[]; timeZone?: string }) {
  return (
    <div className={`${TABLE.wrap} max-h-[26rem] overflow-y-auto`}>
      <table className={TABLE.table}>
        <thead className={`${TABLE.thead} sticky top-0 z-10`}>
          <tr><th className={TABLE.th}>When</th><th className={TABLE.th}>Event</th><th className={TABLE.th}>Where</th>
            <th className={TABLE.th}>Trust</th></tr>
        </thead>
        <tbody className={TABLE.tbody}>
          {events.map((e, i) => (
            <tr key={`${e.occurredAt}-${i}`} className={`${TABLE.tr} align-top`}>
              <td className={`${TABLE.td} whitespace-nowrap text-ink-2 tabular`}>{formatDateTime(e.occurredAt, timeZone)}</td>
              <td className={`${TABLE.td} whitespace-nowrap`}>
                <span className="font-medium text-ink">{humanise(e.type)}</span>
                {e.detail && <span className="block text-xs text-ink-3">{humanise(e.detail)}</span>}
              </td>
              <td className={`${TABLE.td} whitespace-nowrap`}>
                <span className="block text-ink-2">
                  {e.officeName ?? '—'}{e.distanceM !== undefined && e.distanceM !== null && <span className="text-ink-3 tabular"> · {e.distanceM.toLocaleString()} m</span>}
                </span>
                {e.network && <span className="block text-xs text-ink-3">{humanise(e.network)}</span>}
              </td>
              <td className={TABLE.td}>
                <div className="flex flex-col items-start gap-1"><TrustBadge level={e.trustLevel} /><SignalChips signals={e.riskSignals} /></div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
