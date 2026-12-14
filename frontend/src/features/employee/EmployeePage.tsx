import { useQuery } from '@tanstack/react-query'
import { attendanceApi } from '../../api/endpoints'
import type { AttendanceEvent, Today } from '../../api/types'
import { useAuth } from '../../auth/AuthProvider'
import { AttendanceCalendar, HistoryStats } from '../../components/AttendanceHistory'
import { Card, EmptyState, ErrorNote, PageHeader, SignalChips, Spinner, TrustBadge } from '../../components/ui'
import { ensureDevice } from '../../device/deviceKey'
import { formatDateTime, humanise } from '../../lib/format'
import { useLocationTracker } from '../../location/useLocationTracker'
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
    retry: false,
  })
  const today = useQuery({ queryKey: ['me', 'today'], queryFn: attendanceApi.today, refetchInterval: 60_000 })
  const history = useQuery({ queryKey: ['me', 'history'], queryFn: attendanceApi.history })
  const events = useQuery({ queryKey: ['me', 'events'], queryFn: attendanceApi.events })
  const tracker = useLocationTracker(device.data)

  return (
    <div className="space-y-6">
      <PageHeader title="My attendance"
        subtitle="Check-in and check-out happen automatically while this app is open. Your exact location is never stored." />

      <DeviceNotice query={device} />
      {today.isPending ? <Spinner /> : today.isError ? <ErrorNote error={today.error} /> : (
        <TodayCard today={today.data as Today} tracker={tracker} deviceReady={device.data?.device.status === 'ACTIVE'} />
      )}

      <SimulatorPanel onReset={tracker.clear} />

      {history.data && <HistoryStats history={history.data} />}
      {history.data && <AttendanceCalendar history={history.data} />}
      {history.isError && <ErrorNote error={history.error} />}

      <Card title="What the system recorded"
        subtitle="Every ping and the decision made about it. Only distance to the office is kept, never coordinates.">
        {events.data?.length ? <EventsTable events={events.data} timeZone={today.data?.timezone} />
          : <EmptyState>No pings recorded yet.</EmptyState>}
      </Card>
    </div>
  )
}

function EventsTable({ events, timeZone }: { events: AttendanceEvent[]; timeZone?: string }) {
  return (
    <div className="max-h-96 overflow-auto">
      <table className="w-full text-sm">
        <thead className="sticky top-0 bg-surface text-left text-xs text-ink-2">
          <tr><th className="py-2 font-medium">When</th><th className="font-medium">Event</th><th className="font-medium">Where</th>
            <th className="font-medium">Network</th><th className="font-medium">Trust</th></tr>
        </thead>
        <tbody className="divide-y divide-hairline align-top">
          {events.map((e, i) => (
            <tr key={`${e.occurredAt}-${i}`}>
              <td className="whitespace-nowrap py-2 pr-3 tabular">{formatDateTime(e.occurredAt, timeZone)}</td>
              <td className="pr-3">
                {humanise(e.type)}
                {e.detail && <span className="block text-xs text-ink-2">{humanise(e.detail)}</span>}
              </td>
              <td className="pr-3 text-ink-2">
                {e.officeName ?? '—'}{e.distanceM !== undefined && e.distanceM !== null && ` · ${e.distanceM.toLocaleString()} m`}
              </td>
              <td className="pr-3 text-ink-2">{e.network ? humanise(e.network) : '—'}</td>
              <td className="space-y-1"><TrustBadge level={e.trustLevel} /> <SignalChips signals={e.riskSignals} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
