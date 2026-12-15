import { useState } from 'react'
import { CartesianGrid, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { TooltipContentProps } from 'recharts'
import type { WeeklyTrendPoint } from '../../api/types'
import { Card, EmptyState, Segmented, TABLE } from '../../components/ui'
import { pct, shortDay } from '../../lib/format'
import { CHART, DAY_STATUS, SERIES_HEX } from '../../lib/status'

const SERIES = [
  { key: 'wfoPct', status: 'WFO' },
  { key: 'wfhPct', status: 'WFH' },
  { key: 'absentPct', status: 'ABSENT' },
] as const

type View = 'chart' | 'table'

/** Weekly share of working days by mode, all on one 0-100% axis, against the office-presence target. */
export function OrgTrendChart({ data, targetPct }: { data: WeeklyTrendPoint[]; targetPct: number }) {
  const [view, setView] = useState<View>('chart')
  const asTable = view === 'table'
  return (
    <Card title="Weekly trend" subtitle={`Share of working days, last ${data.length} weeks · current week partial`}
      flush={asTable && data.length > 0}
      action={<Segmented label="Weekly trend view" value={view} onChange={setView}
        options={[{ value: 'chart', label: 'Chart' }, { value: 'table', label: 'Table' }]} />}>
      {!data.length ? <EmptyState>No data yet.</EmptyState> : asTable ? <TrendTable data={data} /> : (
        <>
          <ul className="mb-3 flex flex-wrap gap-x-5 gap-y-1.5 text-xs text-ink-2">
            {SERIES.map((s) => (
              <li key={s.key} className="flex items-center gap-1.5">
                <span aria-hidden className="h-0.5 w-4 rounded" style={{ background: SERIES_HEX[s.status] }} />{DAY_STATUS[s.status].label}
              </li>
            ))}
            <li className="flex items-center gap-1.5"><span aria-hidden className="w-4 border-t-2 border-dashed border-ink-2" />Office target ({targetPct}%)</li>
          </ul>
          <div className="h-64" role="img" aria-label="Line chart of weekly office, home and absence percentages">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={data} margin={{ top: 8, right: 8, bottom: 0, left: -16 }}>
                <CartesianGrid vertical={false} stroke={CHART.grid} />
                <XAxis dataKey="weekStart" tickFormatter={shortDay} tick={{ fill: CHART.axis, fontSize: 12 }}
                  axisLine={{ stroke: CHART.grid }} tickLine={false} minTickGap={20} />
                <YAxis domain={[0, 100]} ticks={[0, 25, 50, 75, 100]} tickFormatter={(v) => `${v}%`}
                  tick={{ fill: CHART.axis, fontSize: 12 }} axisLine={false} tickLine={false} />
                <ReferenceLine y={targetPct} stroke={CHART.target} strokeDasharray="4 4" />
                <Tooltip content={TrendTooltip} />
                {SERIES.map((s) => (
                  <Line key={s.key} dataKey={s.key} name={DAY_STATUS[s.status].label} stroke={SERIES_HEX[s.status]}
                    strokeWidth={2} dot={{ r: 3, strokeWidth: 2, stroke: CHART.surface, fill: SERIES_HEX[s.status] }}
                    activeDot={{ r: 5, strokeWidth: 2, stroke: CHART.surface }} isAnimationActive={false} />
                ))}
              </LineChart>
            </ResponsiveContainer>
          </div>
        </>
      )}
    </Card>
  )
}

function TrendTooltip({ active, payload, label }: TooltipContentProps) {
  if (!active || !payload?.length) return null
  const point = payload[0].payload as WeeklyTrendPoint
  return (
    <div className="rounded-lg border border-hairline bg-surface px-3 py-2 text-xs shadow-pop">
      <p className="mb-1 font-medium text-ink">Week of {shortDay(String(label))}</p>
      {SERIES.map((s) => (
        <p key={s.key} className="flex items-center gap-2">
          <span className="h-2.5 w-2.5 rounded-full" style={{ background: SERIES_HEX[s.status] }} />
          <span className="text-ink-2">{DAY_STATUS[s.status].label}</span>
          <span className="ml-auto pl-3 font-medium text-ink tabular">{pct(point[s.key])}</span>
        </p>
      ))}
    </div>
  )
}

function TrendTable({ data }: { data: WeeklyTrendPoint[] }) {
  return (
    <div className={`${TABLE.wrap} max-h-80 overflow-y-auto`}>
      <table className={TABLE.table}>
        <thead className={`${TABLE.thead} sticky top-0 z-10`}>
          <tr><th className={TABLE.th}>Week of</th>
            {SERIES.map((s) => <th key={s.key} className={TABLE.thNum}>{DAY_STATUS[s.status].label}</th>)}</tr>
        </thead>
        <tbody className={TABLE.tbody}>
          {[...data].reverse().map((d) => (
            <tr key={d.weekStart} className={TABLE.tr}><td className={`${TABLE.td} whitespace-nowrap`}>{shortDay(d.weekStart)}</td>
              {SERIES.map((s) => <td key={s.key} className={TABLE.tdNum}>{pct(d[s.key])}</td>)}</tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
