import type { TeamSummary } from '../../api/types'
import { Card, StatusBadge } from '../../components/ui'
import { formatMinutes, formatTime } from '../../lib/format'

const ORDER: Record<string, number> = { PENDING_REVIEW: 0, NOT_CHECKED_IN: 1, ABSENT: 2, WFH: 3, WFO: 4, NO_RECORD: 5 }

/** Who is where today, attention-worthy statuses first. */
export function TodayBoard({ summary, onSelect }: { summary: TeamSummary; onSelect: (userId: string) => void }) {
  const rows = [...summary.memberStatuses].sort((a, b) => (ORDER[a.status] ?? 9) - (ORDER[b.status] ?? 9) || a.name.localeCompare(b.name))
  return (
    <Card title="Today’s board" subtitle="Live status of each member">
      <ul className="divide-y divide-hairline">
        {rows.map((m) => (
          <li key={m.userId} className="flex flex-wrap items-center gap-x-3 gap-y-1 py-2 text-sm">
            <button type="button" onClick={() => onSelect(m.userId)} className="min-w-32 flex-1 text-left font-medium hover:text-brand">
              {m.name}
            </button>
            <StatusBadge status={m.status} />
            {m.late && <span className="text-xs font-medium text-red-700">▲ Late</span>}
            <span className="w-28 text-right text-xs text-ink-2 tabular">
              {m.firstCheckIn ? `${formatTime(m.firstCheckIn)} · ${formatMinutes(m.workedMinutes)}` : ''}
            </span>
          </li>
        ))}
      </ul>
    </Card>
  )
}
