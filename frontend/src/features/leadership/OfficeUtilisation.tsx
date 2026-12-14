import type { OfficeUtilisation as Office } from '../../api/types'
import { Card } from '../../components/ui'
import { pct } from '../../lib/format'

/** Desk planning view: headcount against capacity per office. */
export function OfficeUtilisation({ offices }: { offices: Office[] }) {
  return (
    <Card title="Office utilisation" subtitle="Verified office headcount against capacity, last 30 days">
      <div className="overflow-x-auto">
        <table className="w-full min-w-[640px] text-sm [&_td]:px-2 [&_th]:px-2">
          <thead className="text-left text-xs text-ink-2">
            <tr><th className="py-2 font-medium">Office</th><th className="text-right font-medium">Capacity</th>
              <th className="text-right font-medium">Today</th><th className="text-right font-medium">Avg per day</th>
              <th className="text-right font-medium">Peak</th><th className="w-48 font-medium">Avg utilisation</th></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {offices.map((o) => (
              <tr key={o.officeId}>
                <td className="py-2 font-medium">{o.officeName}</td>
                <td className="text-right tabular">{o.capacity}</td>
                <td className="text-right tabular">{o.todayHeadcount}</td>
                <td className="text-right tabular">{o.avgDailyHeadcount.toFixed(1)}</td>
                <td className="text-right tabular">{o.peakHeadcount}</td>
                <td>
                  <div className="flex items-center gap-2">
                    <div className="h-2 flex-1 rounded-full bg-gray-100" aria-hidden>
                      <div className="h-2 rounded-full bg-series-1" style={{ width: `${Math.min(100, o.avgUtilisationPct)}%` }} />
                    </div>
                    <span className="w-12 text-right tabular">{pct(o.avgUtilisationPct)}</span>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  )
}
