import { useState } from 'react'
import type { MemberRow } from '../../api/types'
import { Avatar, Card, TABLE } from '../../components/ui'
import { pct } from '../../lib/format'

type SortKey = 'name' | 'wfoPct' | 'lateDays' | 'absentDays'

/** 30-day per-member totals; click a name for their day-by-day history. */
export function MembersTable({ members, onSelect }: { members: MemberRow[]; onSelect: (userId: string) => void }) {
  const [sort, setSort] = useState<SortKey>('wfoPct')
  const sorted = [...members].sort((a, b) => sort === 'name' ? a.name.localeCompare(b.name)
    : sort === 'wfoPct' ? a.totals.wfoPct - b.totals.wfoPct
      : b.totals[sort] - a.totals[sort])
  const header = (key: SortKey, label: string, numeric = true) => (
    <th className={numeric ? TABLE.thNum : TABLE.th} aria-sort={sort === key ? (key === 'name' || key === 'wfoPct' ? 'ascending' : 'descending') : undefined}>
      <button type="button" onClick={() => setSort(key)}
        className={`inline-flex items-center gap-1 font-medium ${sort === key ? 'text-ink' : 'hover:text-ink'}`}>
        {label}{sort === key && <span aria-hidden>↓</span>}
      </button>
    </th>
  )
  return (
    <Card flush title="Members" subtitle="Last 30 days · lowest office presence first by default">
      <div className={TABLE.wrap}>
        <table className={`${TABLE.table} min-w-[760px]`}>
          <thead className={TABLE.thead}>
            <tr>
              {header('name', 'Name', false)}
              <th className={TABLE.th}>Office</th>
              {header('wfoPct', 'Office presence')}
              <th className={TABLE.thNum}>Office / home days</th>
              {header('lateDays', 'Late')}
              {header('absentDays', 'Absent')}
              <th className={TABLE.thNum}>Avg office hours</th>
            </tr>
          </thead>
          <tbody className={TABLE.tbody}>
            {sorted.map((m) => (
              <tr key={m.userId} className={TABLE.tr}>
                <td className={`${TABLE.td} py-2.5`}>
                  <button type="button" onClick={() => onSelect(m.userId)}
                    className="inline-flex items-center gap-2.5 whitespace-nowrap font-medium text-ink hover:text-brand hover:underline">
                    <Avatar name={m.name} size="sm" />{m.name}
                  </button>
                </td>
                <td className={`${TABLE.td} py-2.5 whitespace-nowrap text-ink-3`}>{m.homeOffice}</td>
                <td className={`${TABLE.tdNum} py-2.5`}>
                  <span className={m.totals.meetsPolicy ? 'text-ink' : 'font-medium text-red-700'}>
                    {!m.totals.meetsPolicy && <span aria-label="below target">▼ </span>}{pct(m.totals.wfoPct)}
                  </span>
                </td>
                <td className={`${TABLE.tdNum} py-2.5 text-ink-2`}>{m.totals.wfoDays} / {m.totals.wfhDays}</td>
                <td className={`${TABLE.tdNum} py-2.5 text-ink-2`}>{m.totals.lateDays}</td>
                <td className={`${TABLE.tdNum} py-2.5 text-ink-2`}>{m.totals.absentDays}</td>
                <td className={`${TABLE.tdNum} py-2.5 text-ink-2`}>{m.totals.avgWfoHours?.toFixed(1) ?? '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  )
}
