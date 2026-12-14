// Shared by the employee page and the manager's member drill-down: KPI tiles + calendar + table view.
import { useState } from 'react'
import type { DayRecord, History } from '../api/types'
import { formatDay, formatMinutes, formatTime, pct } from '../lib/format'
import { DAY_STATUS, dayStatus } from '../lib/status'
import { Button, Card, StatTile, StatusBadge } from './ui'

const LEGEND = ['WFO', 'WFH', 'PENDING_REVIEW', 'ABSENT'] as const
const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

export function HistoryStats({ history }: { history: History }) {
  const t = history.totals
  return (
    <div className="grid grid-cols-2 gap-3 lg:grid-cols-5">
      <StatTile label="Office presence" value={pct(t.wfoPct)}
        hint={t.meetsPolicy ? `✓ Meets the ${t.policyTargetPct}% target` : `▼ Below the ${t.policyTargetPct}% target`}
        tone={t.meetsPolicy ? 'good' : 'bad'} />
      <StatTile label="Office days" value={t.wfoDays} hint={`of ${t.recordedDays} working days`} />
      <StatTile label="Home days" value={t.wfhDays} />
      <StatTile label="Absent days" value={t.absentDays} hint={t.pendingDays ? `${t.pendingDays} pending review` : undefined} />
      <StatTile label="Late arrivals" value={t.lateDays}
        hint={t.avgWfoHours ? `Avg ${t.avgWfoHours.toFixed(1)} h per office day` : undefined} />
    </div>
  )
}

/** Calendar of the period, one row per week. Each cell carries its status as a colour bar + tooltip + legend. */
export function AttendanceCalendar({ history, title = 'Last 30 days' }: { history: History; title?: string }) {
  const [asTable, setAsTable] = useState(false)
  const byDate = new Map(history.days.map((d) => [d.date, d]))
  const weeks = buildWeeks(history.from, history.to)

  return (
    <Card title={title} subtitle={`${formatDay(history.from)} – ${formatDay(history.to)}`}
      action={<Button variant="ghost" onClick={() => setAsTable(!asTable)}>{asTable ? 'Show calendar' : 'Show table'}</Button>}>
      {asTable ? <DayTable days={history.days} /> : (
        <>
          <div className="grid grid-cols-7 gap-1.5 text-center text-xs text-ink-2">
            {WEEKDAYS.map((d) => <div key={d}>{d}</div>)}
          </div>
          <div className="mt-1.5 grid gap-1.5">
            {weeks.map((week) => (
              <div key={week[0]} className="grid grid-cols-7 gap-1.5">
                {week.map((date) => <DayCell key={date} date={date} record={byDate.get(date)}
                  inRange={date >= history.from && date <= history.to} />)}
              </div>
            ))}
          </div>
          <ul className="mt-4 flex flex-wrap gap-x-4 gap-y-1 text-xs text-ink-2" aria-label="Legend">
            {LEGEND.map((s) => (
              <li key={s} className="flex items-center gap-1.5">
                <span className="h-2.5 w-2.5 rounded-sm" style={{ background: DAY_STATUS[s].color }} />{DAY_STATUS[s].label}
              </li>
            ))}
            <li className="flex items-center gap-1.5"><span className="font-semibold text-ink">L</span>Late arrival</li>
          </ul>
        </>
      )}
    </Card>
  )
}

function DayCell({ date, record, inRange }: { date: string; record?: DayRecord; inRange: boolean }) {
  const day = Number(date.slice(8))
  if (!inRange) return <div className="h-12" />
  const status = record ? dayStatus(record.status) : null
  const tip = record
    ? `${formatDay(date)}: ${status!.label}${record.late ? ' (late)' : ''}`
      + (record.firstCheckIn ? `, in ${formatTime(record.firstCheckIn)}` : '')
      + (record.workedMinutes ? `, ${formatMinutes(record.workedMinutes)}` : '')
    : `${formatDay(date)}: no record`
  return (
    <div title={tip} aria-label={tip}
      className={`flex h-12 flex-col justify-between rounded-md border p-1 text-left text-xs ${record ? 'border-hairline bg-surface' : 'border-transparent bg-gray-50 text-ink-2/60'}`}>
      <span className="flex justify-between">
        <span className="tabular">{day}</span>
        {record?.late && <span className="font-semibold">L</span>}
      </span>
      {status && <span className="h-1.5 rounded-full" style={{ background: status.color }} />}
    </div>
  )
}

function DayTable({ days }: { days: DayRecord[] }) {
  return (
    <div className="max-h-96 overflow-auto">
      <table className="w-full text-sm">
        <thead className="sticky top-0 bg-surface text-left text-xs text-ink-2">
          <tr><th className="py-2 font-medium">Day</th><th className="font-medium">Status</th><th className="font-medium">In</th>
            <th className="font-medium">Out</th><th className="text-right font-medium">Office time</th></tr>
        </thead>
        <tbody className="divide-y divide-hairline">
          {[...days].reverse().map((d) => (
            <tr key={d.date}>
              <td className="py-2">{formatDay(d.date)}</td>
              <td><StatusBadge status={d.status} />{d.late && <span className="ml-2 text-xs text-ink-2">Late</span>}</td>
              <td className="tabular">{formatTime(d.firstCheckIn)}</td>
              <td className="tabular">{formatTime(d.lastCheckOut)}</td>
              <td className="tabular text-right">{formatMinutes(d.workedMinutes)}</td>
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
