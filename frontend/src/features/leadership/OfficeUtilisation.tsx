import type { OfficeUtilisation as Office } from '../../api/types'
import { Card, EmptyState, TABLE } from '../../components/ui'
import { pct } from '../../lib/format'

/** Desk planning view: verified headcount against capacity per office. */
export function OfficeUtilisation({ offices }: { offices: Office[] }) {
  return (
    <Card title="Office utilisation" subtitle="Verified headcount vs capacity, 30 days" flush={offices.length > 0} className="h-full">
      {!offices.length ? <EmptyState>No offices configured.</EmptyState> : (
        <div className={TABLE.wrap}>
          <table className={TABLE.table}>
            <thead className={TABLE.thead}>
              <tr><th className={TABLE.th}>Office</th><th className={TABLE.thNum}>Avg utilisation</th></tr>
            </thead>
            <tbody className={TABLE.tbody}>
              {offices.map((o) => {
                const width = Math.min(100, Math.max(0, o.avgUtilisationPct))
                return (
                  <tr key={o.officeId} className={TABLE.tr}>
                    <td className={`${TABLE.td} py-3.5`}>
                      <p className="font-medium text-ink">{o.officeName}</p>
                      <p className="mt-0.5 text-xs text-ink-3 tabular">Today {o.todayHeadcount} · Peak {o.peakHeadcount}</p>
                    </td>
                    <td className={`${TABLE.td} w-[40%] py-3.5`}>
                      <div className="flex items-baseline justify-end gap-2">
                        <span className="font-semibold text-ink tabular">{pct(o.avgUtilisationPct)}</span>
                      </div>
                      <div className="mt-1.5 h-1.5 rounded-full bg-gray-100" aria-hidden>
                        <div className="h-1.5 rounded-full bg-series-1" style={{ width: `${width}%` }} />
                      </div>
                      <p className="mt-1 text-right text-xs text-ink-3 tabular">avg {o.avgDailyHeadcount.toFixed(1)} of {o.capacity}</p>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </Card>
  )
}
