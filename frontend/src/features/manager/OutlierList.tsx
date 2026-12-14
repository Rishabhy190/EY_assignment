import type { TeamOutliers } from '../../api/types'
import { Card, EmptyState, SeverityBadge } from '../../components/ui'
import { formatDay, humanise } from '../../lib/format'

/** Explainable outliers: each flag states what was observed and the threshold it crossed. */
export function OutlierList({ data, onSelect }: { data: TeamOutliers; onSelect: (userId: string) => void }) {
  return (
    <Card title="Outliers" subtitle={`${formatDay(data.from)} – ${formatDay(data.to)} · ${data.membersEvaluated} members evaluated`}>
      {!data.outliers.length ? <EmptyState>No one stands out in this period.</EmptyState> : (
        <ul className="space-y-3">
          {data.outliers.map((m) => (
            <li key={m.userId} className="rounded-lg border border-hairline p-3">
              <div className="flex items-center justify-between gap-2">
                <button type="button" onClick={() => onSelect(m.userId)} className="font-medium text-brand hover:underline">
                  {m.name}
                </button>
                <SeverityBadge severity={m.highestSeverity} />
              </div>
              <ul className="mt-2 space-y-1.5 text-sm">
                {m.flags.map((f) => (
                  <li key={f.rule} className="flex gap-2">
                    <span aria-hidden className={f.severity === 'HIGH' ? 'text-red-700' : 'text-orange-700'}>
                      {f.severity === 'HIGH' ? '▲' : '●'}
                    </span>
                    <span>
                      <span className="font-medium">{humanise(f.rule)}:</span> {f.reason}
                      <span className="block text-xs text-ink-2">Observed {f.observed} · threshold {f.threshold}</span>
                    </span>
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}
