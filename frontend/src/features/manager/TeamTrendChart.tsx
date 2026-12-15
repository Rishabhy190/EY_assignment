import { useState } from 'react'
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { TooltipContentProps } from 'recharts'
import type { TrendPoint } from '../../api/types'
import { Card, EmptyState, Segmented, TABLE } from '../../components/ui'
import { formatDay, shortDay } from '../../lib/format'
import { CHART, DAY_STATUS, SERIES_HEX } from '../../lib/status'

// Bottom-to-top stack order = legend order = fixed palette slots.
const SERIES = [
  { key: 'wfo', status: 'WFO' },
  { key: 'wfh', status: 'WFH' },
  { key: 'pendingReview', status: 'PENDING_REVIEW' },
  { key: 'absent', status: 'ABSENT' },
] as const

type View = 'chart' | 'table'

/** Daily team make-up over the last 30 days: one stacked bar per working day (counts of people). */
export function TeamTrendChart({ data }: { data: TrendPoint[] }) {
  const [view, setView] = useState<View>('chart')
  return (
    <Card flush title="Daily attendance" subtitle="Last 30 days · people per status"
      action={<Segmented label="Daily attendance view" value={view} onChange={setView}
        options={[{ value: 'chart', label: 'Chart' }, { value: 'table', label: 'Table' }]} />}>
      {!data.length ? <EmptyState>No attendance recorded in this period.</EmptyState> : view === 'table' ? <TrendTable data={data} /> : (
        <div className="px-3 pb-4 pt-5 sm:px-5">
          <div className="h-72" role="img" aria-label="Stacked bar chart of daily team attendance by status">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={data} margin={{ top: 4, right: 4, bottom: 0, left: -20 }} barCategoryGap="20%">
                <CartesianGrid vertical={false} stroke={CHART.grid} />
                <XAxis dataKey="date" tickFormatter={shortDay} tick={{ fill: CHART.axis, fontSize: 12 }}
                  axisLine={{ stroke: CHART.grid }} tickLine={false} minTickGap={16} />
                <YAxis allowDecimals={false} tick={{ fill: CHART.axis, fontSize: 12 }} axisLine={false} tickLine={false} />
                <Tooltip content={TrendTooltip} cursor={{ fill: 'rgba(0,0,0,0.04)' }} />
                <Legend content={SeriesLegend} />
                {SERIES.map((s, i) => (
                  <Bar key={s.key} dataKey={s.key} name={DAY_STATUS[s.status].label} stackId="day"
                    fill={SERIES_HEX[s.status]} stroke={CHART.surface} strokeWidth={1}
                    radius={i === SERIES.length - 1 ? [4, 4, 0, 0] : 0} maxBarSize={28} />
                ))}
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}
    </Card>
  )
}

/** Legend in stack order (Recharts would otherwise sort it), so it reads like the bars bottom-up. */
function SeriesLegend() {
  return (
    <ul className="mt-3 flex flex-wrap justify-center gap-x-4 gap-y-1 text-xs text-ink-2">
      {SERIES.map((s) => (
        <li key={s.key} className="flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm" style={{ background: SERIES_HEX[s.status] }} />{DAY_STATUS[s.status].label}
        </li>
      ))}
    </ul>
  )
}

function TrendTooltip({ active, payload, label }: TooltipContentProps) {
  if (!active || !payload?.length) return null
  const point = payload[0].payload as TrendPoint
  return (
    <div className="rounded-lg border border-hairline bg-surface px-3 py-2 text-xs shadow-pop">
      <p className="mb-1 font-medium text-ink">{formatDay(String(label))}</p>
      {[...SERIES].reverse().map((s) => (
        <p key={s.key} className="flex items-center gap-2">
          <span className="h-2.5 w-2.5 rounded-sm" style={{ background: SERIES_HEX[s.status] }} />
          <span className="text-ink-2">{DAY_STATUS[s.status].label}</span>
          <span className="ml-auto pl-3 font-medium text-ink tabular">{point[s.key]}</span>
        </p>
      ))}
    </div>
  )
}

function TrendTable({ data }: { data: TrendPoint[] }) {
  return (
    <div className={`${TABLE.wrap} max-h-96 overflow-y-auto`}>
      <table className={TABLE.table}>
        <thead className={`${TABLE.thead} sticky top-0 z-10`}>
          <tr><th className={TABLE.th}>Day</th>
            {SERIES.map((s) => <th key={s.key} className={TABLE.thNum}>{DAY_STATUS[s.status].label}</th>)}</tr>
        </thead>
        <tbody className={TABLE.tbody}>
          {[...data].reverse().map((d) => (
            <tr key={d.date} className={TABLE.tr}><td className={`${TABLE.td} whitespace-nowrap py-2`}>{formatDay(d.date)}</td>
              {SERIES.map((s) => <td key={s.key} className={`${TABLE.tdNum} py-2`}>{d[s.key]}</td>)}</tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
