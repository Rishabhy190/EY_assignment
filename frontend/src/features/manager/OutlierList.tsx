import { useState } from 'react'
import type { MemberOutliers, TeamOutliers } from '../../api/types'
import { Avatar, Badge, Card, EmptyState, SeverityBadge } from '../../components/ui'
import { formatDay, humanise } from '../../lib/format'
import { SEVERITY } from '../../lib/status'

// The leave caveat is shown once in the card footer instead of inside every absence flag.
const LEAVE_CAVEAT = /\s*Approved leave is not (yet )?modell?ed;? check before acting\.?/i

/** Explainable outliers: each flag states what was observed and the threshold it crossed (expand a row to see it). */
export function OutlierList({ data, onSelect }: { data: TeamOutliers; onSelect: (userId: string) => void }) {
  return (
    <Card flush title="Outliers"
      subtitle={`${formatDay(data.from)} – ${formatDay(data.to)} · ${data.membersEvaluated} evaluated`}
      footer={data.outliers.length > 0 && 'Approved leave is not modelled yet, so check absences before acting.'}>
      {!data.outliers.length ? <EmptyState>No one stands out in this period.</EmptyState> : (
        <ul className="divide-y divide-hairline">
          {data.outliers.map((m) => <OutlierRow key={m.userId} member={m} onSelect={onSelect} />)}
        </ul>
      )}
    </Card>
  )
}

function OutlierRow({ member: m, onSelect }: { member: MemberOutliers; onSelect: (userId: string) => void }) {
  const [open, setOpen] = useState(false)
  const panelId = `outlier-${m.userId}`
  return (
    <li>
      <div className="flex items-start gap-3 px-5 py-3">
        <span className="mt-0.5"><Avatar name={m.name} size="sm" /></span>
        <div className="min-w-0 flex-1">
          <div className="flex items-center justify-between gap-2">
            <button type="button" onClick={() => onSelect(m.userId)}
              className="truncate text-sm font-medium text-ink hover:text-brand hover:underline">
              {m.name}
            </button>
            <SeverityBadge severity={m.highestSeverity} />
          </div>
          <div className="mt-1.5 flex flex-wrap items-center gap-1">
            {m.flags.map((f) => <Badge key={f.rule} tone="neutral">{humanise(f.rule)}</Badge>)}
            <button type="button" onClick={() => setOpen(!open)} aria-expanded={open} aria-controls={panelId}
              className="ml-1 inline-flex items-center gap-1 rounded text-xs font-medium text-ink-3 hover:text-ink">
              <svg aria-hidden viewBox="0 0 16 16" className={`h-3 w-3 transition-transform ${open ? 'rotate-90' : ''}`}>
                <path d="M6 4l4 4-4 4" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" />
              </svg>
              {open ? 'Hide details' : 'Details'}
            </button>
          </div>
          {open && (
            <ul id={panelId} className="mt-3 space-y-2.5 border-l-2 border-hairline pl-3">
              {m.flags.map((f) => (
                <li key={f.rule} className="text-[13px]">
                  <p className="flex items-center gap-1.5 font-medium text-ink">
                    <span aria-label={`${SEVERITY[f.severity].label} severity`}
                      className={f.severity === 'HIGH' ? 'text-red-700' : 'text-orange-700'}>{SEVERITY[f.severity].icon}</span>
                    {humanise(f.rule)}
                  </p>
                  <p className="mt-0.5 text-ink-2">{f.reason.replace(LEAVE_CAVEAT, '')}</p>
                  <p className="mt-0.5 text-xs text-ink-3 tabular">Observed {f.observed} · threshold {f.threshold}</p>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </li>
  )
}
