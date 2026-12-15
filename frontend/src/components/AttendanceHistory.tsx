// Shared by the employee page and the manager's member drill-down: KPI strip + calendar + table view.
// Both pieces size themselves to their container (not the viewport), so they work in the narrow drawer too.
import { useState } from 'react'
import type { DayRecord, History } from '../api/types'
import { formatDay, formatMinutes, formatTime, pct } from '../lib/format'
import { DAY_STATUS, dayStatus } from '../lib/status'
import { Card, Segmented, Stat, StatusBadge, TABLE } from './ui'

const LEGEND = ['WFO', 'WFH', 'PENDING_REVIEW', 'ABSENT'] as const
const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

/**
 * KPI strip in the StatGroup style (one card, hairline-divided cells), but laid out with a container query:
 * two columns with the headline figure spanning the top row when narrow, five in a row when there is room.
 */
export function HistoryStats({ history }: { history: History }) {
  const t = history.totals
  return (
    <div className="@container overflow-hidden rounded-xl border border-hairline bg-hairline shadow-card">
      <dl className="grid grid-cols-2 gap-px @2xl:grid-cols-5">
        <div className="col-span-2 grid @2xl:col-span-1">
          <Stat label="Office presence" value={pct(t.wfoPct)}
            hint={t.meetsPolicy ? `✓ Meets ${t.policyTargetPct}% target` : `▼ Below ${t.policyTargetPct}% target`}
            tone={t.meetsPolicy ? 'good' : 'bad'} />
        </div>
        <Stat label="Office days" value={t.wfoDays} hint={`of ${t.recordedDays} working days`} />
        <Stat label="Home days" value={t.wfhDays} />
        <Stat label="Absent days" value={t.absentDays} hint={t.pendingDays ? `${t.pendingDays} pending review` : undefined} />
        <Stat label="Late arrivals" value={t.lateDays}
          hint={t.avgWfoHours ? `Avg ${t.avgWfoHours.toFixed(1)} h per office day` : undefined} />
      </dl>
    </div>
  )
}

type View = 'calendar' | 'table'

/** Calendar of the period, one row per week. Each cell carries its status as a tint + colour bar + tooltip + legend. */
export function AttendanceCalendar({ history, title = 'Last 30 days', timeZone }: {
  history: History; title?: string; timeZone?: string
}) {
  const [view, setView] = useState<View>('calendar')
  const byDate = new Map(history.days.map((d) => [d.date, d]))
  const weeks = buildWeeks(history.from, history.to)

  return (
    <Card flush title={title} subtitle={`${formatDay(history.from)} – ${formatDay(history.to)}`}
      action={<Segmented label="View" value={view} onChange={setView}
        options={[{ value: 'calendar', label: 'Calendar' }, { value: 'table', label: 'Table' }]} />}>
      {view === 'table' ? <DayTable days={history.days} timeZone={timeZone} /> : (
        <div className="p-5">
          <div className="grid grid-cols-7 gap-1.5 text-center text-[11px] font-medium text-ink-3">
            {WEEKDAYS.map((d) => <div key={d}>{d}</div>)}
          </div>
          <div className="mt-2 grid gap-1.5">
            {weeks.map((week) => (
              <div key={week[0]} className="grid grid-cols-7 gap-1.5">
                {week.map((date) => <DayCell key={date} date={date} record={byDate.get(date)}
                  inRange={date >= history.from && date <= history.to} timeZone={timeZone} />)}
              </div>
            ))}
          </div>
          <ul className="mt-4 flex flex-wrap gap-x-4 gap-y-1.5 border-t border-hairline pt-4 text-xs text-ink-3" aria-label="Legend">
            {LEGEND.map((s) => (
              <li key={s} className="flex items-center gap-1.5">
                <span aria-hidden className="h-2 w-2 rounded-full" style={{ background: DAY_STATUS[s].color }} />{DAY_STATUS[s].label}
              </li>
            ))}
            <li className="flex items-center gap-1.5"><span aria-hidden className="text-[10px] font-semibold text-ink-2">L</span>Late arrival</li>
          </ul>
        </div>
      )}
    </Card>
  )
}

function DayCell({ date, record, inRange, timeZone }: { date: string; record?: DayRecord; inRange: boolean; timeZone?: string }) {
  const day = Number(date.slice(8))
  if (!inRange) return <div className="h-10" />
  const status = record ? dayStatus(record.status) : null
  const tip = record
    ? `${formatDay(date)}: ${status!.label}${record.late ? ' (late)' : ''}`
      + (record.firstCheckIn ? `, in ${formatTime(record.firstCheckIn, timeZone)}` : '')
      + (record.workedMinutes ? `, ${formatMinutes(record.workedMinutes)}` : '')
    : `${formatDay(date)}: no record`
  return (
    <div title={tip} aria-label={tip}
      style={status ? { background: `color-mix(in srgb, ${status.color} 7%, var(--color-surface))` } : undefined}
      className={`relative flex h-10 flex-col justify-between overflow-hidden rounded-md px-1.5 pb-1.5 pt-1 text-[11px] ${status
        ? 'text-ink-2' : 'bg-subtle text-ink-3/60'}`}>
      <span className="flex items-center justify-between">
        <span className="tabular font-medium">{day}</span>
        {record?.late && <span className="text-[10px] font-semibold text-ink-2">L</span>}
      </span>
      {status && <span className="h-1 rounded-full" style={{ background: status.color }} />}
    </div>
  )
}

function DayTable({ days, timeZone }: { days: DayRecord[]; timeZone?: string }) {
  return (
    <div className={`${TABLE.wrap} max-h-96 overflow-y-auto`}>
      <table className={TABLE.table}>
        <thead className={`${TABLE.thead} sticky top-0 z-10`}>
          <tr><th className={TABLE.th}>Day</th><th className={TABLE.th}>Status</th><th className={TABLE.thNum}>In</th>
            <th className={TABLE.thNum}>Out</th><th className={TABLE.thNum}>Office time</th></tr>
        </thead>
        <tbody className={TABLE.tbody}>
          {[...days].reverse().map((d) => (
            <tr key={d.date} className={TABLE.tr}>
              <td className={`${TABLE.td} whitespace-nowrap`}>{formatDay(d.date)}</td>
              <td className={`${TABLE.td} whitespace-nowrap`}><StatusBadge status={d.status} />{d.late && <span className="ml-2 text-xs text-ink-3">Late</span>}</td>
              <td className={`${TABLE.tdNum} whitespace-nowrap`}>{formatTime(d.firstCheckIn, timeZone)}</td>
              <td className={`${TABLE.tdNum} whitespace-nowrap`}>{formatTime(d.lastCheckOut, timeZone)}</td>
              <td className={`${TABLE.tdNum} whitespace-nowrap`}>{formatMinutes(d.workedMinutes)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

/** Dates from the Monday on or before `from` to the Sunday on or after `to`, grouped in weeks. */
function buildWeeks(from: string, to: string): string[][] {
  const start = new Date(`${from}T00:00:00Z`)
  start.setUTCDate(start.getUTCDate() - ((start.getUTCDay() + 6) % 7))
  const end = new Date(`${to}T00:00:00Z`)
  const weeks: string[][] = []
  for (const d = start; d <= end;) {
    const week: string[] = []
    for (let i = 0; i < 7; i++) {
      week.push(d.toISOString().slice(0, 10))
      d.setUTCDate(d.getUTCDate() + 1)
    }
    weeks.push(week)
  }
  return weeks
}
