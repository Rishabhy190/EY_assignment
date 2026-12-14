import { useQuery } from '@tanstack/react-query'
import { leadershipApi } from '../../api/endpoints'
import { ErrorNote, PageHeader, Spinner, StatTile } from '../../components/ui'
import { formatDay, pct } from '../../lib/format'
import { OfficeUtilisation } from './OfficeUtilisation'
import { OrgTrendChart } from './OrgTrendChart'
import { TeamComparison } from './TeamComparison'

/** Organisation-wide aggregates only: leadership never sees an individual's attendance. */
export function LeadershipPage() {
  const overview = useQuery({ queryKey: ['org', 'overview'], queryFn: leadershipApi.overview })
  const trend = useQuery({ queryKey: ['org', 'trend'], queryFn: () => leadershipApi.trend(12) })
  const teams = useQuery({ queryKey: ['org', 'teams'], queryFn: leadershipApi.teams })
  const offices = useQuery({ queryKey: ['org', 'offices'], queryFn: leadershipApi.offices })
  const o = overview.data
  const target = o?.policyTargetPct ?? 60

  return (
    <div className="space-y-6">
      <PageHeader title="Organisation"
        subtitle={o ? `${formatDay(o.from)} – ${formatDay(o.to)} · aggregated, no individual records` : 'Aggregated, no individual records'} />
      {overview.isPending && <Spinner />}
      {overview.isError && <ErrorNote error={overview.error} />}
      {o && (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
          <StatTile label="Employees" value={o.employees} hint={`${o.teams} teams`} />
          <StatTile label="Office presence" value={pct(o.wfoPct)}
            hint={o.wfoPct >= target ? `✓ At or above ${target}% target` : `▼ Below ${target}% target`}
            tone={o.wfoPct >= target ? 'good' : 'bad'} />
          <StatTile label="Working from home" value={pct(o.wfhPct)} />
          <StatTile label="Absence" value={pct(o.absencePct)} />
          <StatTile label="Meeting the policy" value={pct(o.policyCompliancePct)} hint="of employees" />
          <StatTile label="Late arrivals" value={pct(o.latePct)}
            hint={`${o.openIntegrityAlerts} check-ins awaiting review`} />
        </div>
      )}
      {trend.data && <OrgTrendChart data={trend.data} targetPct={target} />}
      {trend.isError && <ErrorNote error={trend.error} />}
      {teams.data && <TeamComparison teams={teams.data} targetPct={target} />}
      {offices.data && <OfficeUtilisation offices={offices.data} />}
    </div>
  )
}
