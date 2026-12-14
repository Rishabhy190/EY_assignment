import { useState } from 'react'
import type { MemberRow } from '../../api/types'
import { Card } from '../../components/ui'
import { pct } from '../../lib/format'

type SortKey = 'name' | 'wfoPct' | 'lateDays' | 'absentDays'

/** 30-day per-member totals; click a name for their day-by-day history. */
export function MembersTable({ members, onSelect }: { members: MemberRow[]; onSelect: (userId: string) => void }) {
  const [sort, setSort] = useState<SortKey>('wfoPct')
  const sorted = [...members].sort((a, b) => sort === 'name' ? a.name.localeCompare(b.name)
    : sort === 'wfoPct' ? a.totals.wfoPct - b.totals.wfoPct
      : b.totals[sort] - a.totals[sort])
  const header = (key: SortKey, label: string, align = 'text-right') => (
    <th className={`font-medium ${align}`}>
      <button type="button" onClick={() => setSort(key)} className={sort === key ? 'text-ink' : 'hover:text-ink'}>
        {label}{sort === key ? ' ↓' : ''}
      </button>
    </th>
  )
  return (
    <Card title="Members, last 30 days" subtitle="Sorted to surface who may need a conversation first">
      <div className="overflow-x-auto">
        <table className="w-full min-w-[720px] text-sm [&_td]:px-2 [&_th]:px-2">
          <thead className="text-left text-xs text-ink-2">
            <tr>{header('name', 'Name', 'text-left py-2')}<th className="font-medium">Office</th>
              {header('wfoPct', 'Office presence')}<th className="text-right font-medium">Office / Home days</th>
              {header('lateDays', 'Late')}{header('absentDays', 'Absent')}<th className="text-right font-medium">Avg office hours</th></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {sorted.map((m) => (
              <tr key={m.userId}>
                <td className="py-2"><button type="button" onClick={() => onSelect(m.userId)}
                  className="font-medium text-brand hover:underline">{m.name}</button></td>
                <td className="text-ink-2">{m.homeOffice}</td>
                <td className="text-right tabular">
                  <span className={m.totals.meetsPolicy ? '' : 'font-medium text-red-700'}>
                    {!m.totals.meetsPolicy && <span aria-label="below target">▼ </span>}{pct(m.totals.wfoPct)}
                  </span>
                </td>
                <td className="text-right tabular">{m.totals.wfoDays} / {m.totals.wfhDays}</td>
                <td className="text-right tabular">{m.totals.lateDays}</td>
                <td className="text-right tabular">{m.totals.absentDays}</td>
                <td className="text-right tabular">{m.totals.avgWfoHours?.toFixed(1) ?? '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  )
}
