import { Bar, BarChart, CartesianGrid, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { TooltipContentProps } from 'recharts'
import type { TeamComparison as Team } from '../../api/types'
import { Card } from '../../components/ui'
import { pct } from '../../lib/format'
import { CHART, SERIES_HEX } from '../../lib/status'

/** Office presence per team, sorted, against the target; the table carries the other measures. */
export function TeamComparison({ teams, targetPct }: { teams: Team[]; targetPct: number }) {
  const sorted = [...teams].sort((a, b) => b.wfoPct - a.wfoPct)
  return (
    <Card title="Team comparison" subtitle="Office presence over the last 30 days">
      <div style={{ height: Math.max(160, sorted.length * 44 + 40) }} role="img"
        aria-label="Horizontal bar chart of office presence by team with the target line">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={sorted} layout="vertical" margin={{ top: 16, right: 40, bottom: 0, left: 8 }}>
            <CartesianGrid horizontal={false} stroke={CHART.grid} />
            <XAxis type="number" domain={[0, 100]} ticks={[0, 25, 50, 75, 100]} tickFormatter={(v) => `${v}%`}
              tick={{ fill: CHART.axis, fontSize: 12 }} axisLine={false} tickLine={false} />
            <YAxis type="category" dataKey="teamName" width={150} tick={{ fill: CHART.axis, fontSize: 12 }}
              axisLine={{ stroke: CHART.grid }} tickLine={false} />
            <Tooltip content={TeamTooltip} cursor={{ fill: 'rgba(0,0,0,0.04)' }} />
            <Bar dataKey="wfoPct" name="Office presence" fill={SERIES_HEX.WFO} radius={[0, 4, 4, 0]} barSize={20}
              isAnimationActive={false}
              label={{ position: 'right', fill: CHART.axis, fontSize: 12, formatter: (v: unknown) => pct(Number(v)) }} />
            <ReferenceLine x={targetPct} stroke={CHART.target} strokeDasharray="4 4"
              label={{ value: `Target ${targetPct}%`, position: 'top', fill: CHART.target, fontSize: 12 }} />
          </BarChart>
        </ResponsiveContainer>
      </div>

      <div className="mt-4 overflow-x-auto">
        <table className="w-full min-w-[720px] text-sm [&_td]:px-2 [&_th]:px-2">
          <thead className="text-left text-xs text-ink-2">
            <tr><th className="py-2 font-medium">Team</th><th className="font-medium">Manager</th>
              <th className="text-right font-medium">Members</th><th className="text-right font-medium">Office presence</th>
              <th className="text-right font-medium">Meeting target</th><th className="text-right font-medium">Late</th>
              <th className="text-right font-medium">Absence</th><th className="text-right font-medium">Outliers</th>
              <th className="text-right font-medium">Open reviews</th></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {sorted.map((t) => (
              <tr key={t.teamId}>
                <td className="py-2 font-medium">{t.teamName}</td>
                <td className="text-ink-2">{t.managerName ?? '—'}</td>
                <td className="text-right tabular">{t.members}</td>
                <td className="text-right tabular">
                  <span className={t.wfoPct < targetPct ? 'font-medium text-red-700' : ''}>
                    {t.wfoPct < targetPct && <span aria-label="below target">▼ </span>}{pct(t.wfoPct)}
                  </span>
                </td>
                <td className="text-right tabular">{pct(t.policyCompliancePct)} of people</td>
                <td className="text-right tabular">{pct(t.latePct)}</td>
                <td className="text-right tabular">{pct(t.absencePct)}</td>
                <td className="text-right tabular">{t.outliers}</td>
                <td className="text-right tabular">{t.openIntegrityAlerts}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  )
}

function TeamTooltip({ active, payload }: TooltipContentProps) {
  if (!active || !payload?.length) return null
  const t = payload[0].payload as Team
  return (
    <div className="rounded-lg border border-hairline bg-surface px-3 py-2 text-xs shadow-md">
      <p className="mb-1 font-medium">{t.teamName}</p>
      <p className="text-ink-2">Office presence <span className="font-medium text-ink tabular">{pct(t.wfoPct)}</span></p>
      <p className="text-ink-2">Meeting target <span className="font-medium text-ink tabular">{pct(t.policyCompliancePct)}</span> of {t.members}</p>
    </div>
  )
}
