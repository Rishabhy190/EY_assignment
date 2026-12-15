import type { MemberToday, TeamSummary } from '../../api/types'
import { Avatar, Card } from '../../components/ui'
import { formatMinutes, formatTime } from '../../lib/format'
import { dayStatus } from '../../lib/status'

// Attention-worthy statuses first; anything unexpected falls into the last group.
const GROUPS = ['PENDING_REVIEW', 'NOT_CHECKED_IN', 'ABSENT', 'WFH', 'WFO', 'NO_RECORD'] as const

/** Who is where today, grouped by status so a glance answers "who is missing?". */
export function TodayBoard({ summary, onSelect, timeZone }: {
  summary: TeamSummary; onSelect: (userId: string) => void; timeZone?: string
}) {
  const byGroup = new Map<string, MemberToday[]>()
  for (const m of summary.memberStatuses) {
    const key = (GROUPS as readonly string[]).includes(m.status) ? m.status : 'NO_RECORD'
    byGroup.set(key, [...(byGroup.get(key) ?? []), m])
  }
  const groups = GROUPS.filter((g) => byGroup.has(g))

  return (
    <Card flush title="Today’s board" subtitle="Live status, grouped">
      <div className="divide-y divide-hairline">
        {groups.map((g) => {
          const s = dayStatus(g)
          const people = byGroup.get(g)!.sort((a, b) => a.name.localeCompare(b.name))
          return (
            <section key={g} aria-label={s.label} className="px-5 py-4">
              <h3 className="mb-2.5 flex items-center gap-2 text-xs font-medium text-ink-3">
                <span aria-hidden className="h-2 w-2 rounded-full" style={{ background: s.color }} />
                <span className="text-ink-2">{s.label}</span>
                <span className="tabular">{people.length}</span>
              </h3>
              <ul className="flex flex-wrap gap-1.5">
                {people.map((m) => <PersonChip key={m.userId} member={m} onSelect={onSelect} timeZone={timeZone} />)}
              </ul>
            </section>
          )
        })}
      </div>
    </Card>
  )
}

function PersonChip({ member: m, onSelect, timeZone }: { member: MemberToday; onSelect: (userId: string) => void; timeZone?: string }) {
  const time = m.firstCheckIn ? `${formatTime(m.firstCheckIn, timeZone)} · ${formatMinutes(m.workedMinutes)}` : null
  return (
    <li>
      <button type="button" onClick={() => onSelect(m.userId)}
        className="inline-flex items-center gap-2 rounded-full border border-hairline bg-surface py-1 pl-1 pr-3 text-[13px] text-ink transition-colors hover:border-hairline-strong hover:bg-subtle">
        <Avatar name={m.name} size="sm" />
        <span className="font-medium">{m.name}</span>
        {time && <span className="text-xs text-ink-3 tabular">{time}</span>}
        {m.late && <span className="text-xs font-medium text-red-700">▲ Late</span>}
      </button>
    </li>
  )
}
