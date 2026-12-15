import { useSyncExternalStore, useState } from 'react'
import { Bar, BarChart, CartesianGrid, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { TooltipContentProps } from 'recharts'
import type { TeamComparison as Team } from '../../api/types'
import { Card, EmptyState, Segmented, TABLE } from '../../components/ui'
import { pct } from '../../lib/format'
import { CHART, SERIES_HEX } from '../../lib/status'

type View = 'chart' | 'table'

const NARROW = '(max-width: 639px)'
/** Local helper: true on phone widths, so the category axis can give the bars more room. */
function useNarrow() {
  return useSyncExternalStore(
    (cb) => { const m = window.matchMedia(NARROW); m.addEventListener('change', cb); return () => m.removeEventListener('change', cb) },
    () => window.matchMedia(NARROW).matches,
    () => false)
}

/** Office presence per team, sorted, against the target; the table view carries the other measures. */
export function TeamComparison({ teams, targetPct }: { teams: Team[]; targetPct: number }) {
  const [view, setView] = useState<View>('chart')
  const sorted = [...teams].sort((a, b) => b.wfoPct - a.wfoPct)
  const asTable = view === 'table'
  const narrow = useNarrow()
  return (
    <Card title="Team comparison" subtitle="Office presence, last 30 days" flush={asTable && sorted.length > 0}
      className="h-full"
      action={<Segmented label="Team comparison view" value={view} onChange={setView}
        options={[{ value: 'chart', label: 'Chart' }, { value: 'table', label: 'Table' }]} />}>
      {!sorted.length ? <EmptyState>No teams yet.</EmptyState> : asTable ? <TeamTable teams={sorted} targetPct={targetPct} /> : (
        <>
          <ul className="mb-1 flex flex-wrap gap-x-5 gap-y-1.5 text-xs text-ink-2">
            <li className="flex items-center gap-1.5">
              <span aria-hidden className="h-2.5 w-2.5 rounded-sm" style={{ background: SERIES_HEX.WFO }} />Office presence
            </li>
            <li className="flex items-center gap-1.5"><span aria-hidden className="w-4 border-t-2 border-dashed border-ink-2" />Target ({targetPct}%)</li>
          </ul>
          <div style={{ height: Math.max(160, sorted.length * 40 + 32) }} role="img"
            aria-label="Horizontal bar chart of office presence by team with the target line">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={sorted} layout="vertical" margin={{ top: 8, right: narrow ? 36 : 40, bottom: 0, left: 0 }}>
                <CartesianGrid horizontal={false} stroke={CHART.grid} />
                <XAxis type="number" domain={[0, 100]} ticks={[0, 25, 50, 75, 100]} tickFormatter={(v) => `${v}%`}
                  tick={{ fill: CHART.axis, fontSize: 12 }} axisLine={false} tickLine={false} />
                <YAxis type="category" dataKey="teamName" width={narrow ? 92 : 140} tick={{ fill: CHART.axis, fontSize: narrow ? 11 : 12 }}
                  axisLine={{ stroke: CHART.grid }} tickLine={false} />
                <Tooltip content={TeamTooltip} cursor={{ fill: 'rgba(0,0,0,0.04)' }} />
                <Bar dataKey="wfoPct" name="Office presence" fill={SERIES_HEX.WFO} radius={[0, 4, 4, 0]} barSize={16}
                  isAnimationActive={false}
                  label={{ position: 'right', fill: CHART.axis, fontSize: 12, formatter: (v: unknown) => pct(Number(v)) }} />
                <ReferenceLine x={targetPct} stroke={CHART.target} strokeDasharray="4 4" />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </>
      )}
    </Card>
  )
}

// The table shares a two-thirds-width card, so cells are a little tighter than TABLE's defaults.
const CELL = 'whitespace-nowrap px-3 first:pl-5 last:pr-5'
const TH = `${CELL} py-2.5 font-medium`
const TH_NUM = `${TH} text-right`
const TD = `${CELL} py-3 align-middle`
const TD_NUM = `${TD} text-right tabular`

function TeamTable({ teams, targetPct }: { teams: Team[]; targetPct: number }) {
  return (
    <div className={TABLE.wrap}>
      <table className={`${TABLE.table} min-w-[600px]`}>
        <thead className={TABLE.thead}>
          <tr>
            <th className={TH}>Team</th>
            <th className={TH_NUM}>Office presence</th>
            <th className={TH_NUM} title="Share of team members meeting the office-presence target">Meeting target</th>
            <th className={TH_NUM}>Late</th>
            <th className={TH_NUM}>Absence</th>
            <th className={TH_NUM}>Outliers</th>
            <th className={TH_NUM} title="Check-ins awaiting review">Open reviews</th>
          </tr>
        </thead>
        <tbody className={TABLE.tbody}>
          {teams.map((t) => {
            const below = t.wfoPct < targetPct
            return (
              <tr key={t.teamId} className={TABLE.tr}>
                <td className={TD}>
                  <p className="font-medium text-ink">{t.teamName}</p>
                  <p className="mt-0.5 text-xs text-ink-3">
                    {t.managerName ? `${t.managerName} · ` : ''}<span className="tabular">{t.members}</span> members
                  </p>
                </td>
                <td className={TD_NUM}>
                  <span className={below ? 'font-medium text-red-700' : ''}>
                    {below && <span aria-label="below target">▼ </span>}{pct(t.wfoPct)}
                  </span>
                </td>
                <td className={TD_NUM}>{pct(t.policyCompliancePct)}</td>
                <td className={TD_NUM}>{pct(t.latePct)}</td>
                <td className={TD_NUM}>{pct(t.absencePct)}</td>
                <td className={TD_NUM}>{t.outliers}</td>
                <td className={TD_NUM}>{t.openIntegrityAlerts}</td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

function TeamTooltip({ active, payload }: TooltipContentProps) {
  if (!active || !payload?.length) return null
  const t = payload[0].payload as Team
  return (
    <div className="rounded-lg border border-hairline bg-surface px-3 py-2 text-xs shadow-pop">
      <p className="mb-1 font-medium text-ink">{t.teamName}</p>
      <p className="text-ink-2">Office presence <span className="font-medium text-ink tabular">{pct(t.wfoPct)}</span></p>
      <p className="text-ink-2">Meeting target <span className="font-medium text-ink tabular">{pct(t.policyCompliancePct)}</span> of {t.members}</p>
    </div>
  )
}
