import { useQuery } from '@tanstack/react-query'
import { leadershipApi } from '../../api/endpoints'
import { ErrorNote, PageHeader, Spinner, Stat, StatGroup } from '../../components/ui'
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
  const onTarget = o ? o.wfoPct >= target : false

  return (
    <div className="space-y-6">
      <PageHeader title="Organisation"
        meta={o ? `${formatDay(o.from)} – ${formatDay(o.to)}` : undefined}
        subtitle="Aggregated attendance · no individual records" />
      {overview.isPending && <Spinner />}
      {overview.isError && <ErrorNote error={overview.error} />}
      {o && (
        <StatGroup columns={6}>
          <Stat label="Employees" value={o.employees} hint={`${o.teams} teams`} />
          <Stat label="Office presence" value={pct(o.wfoPct)}
            hint={onTarget ? `✓ Meets ${target}% target` : `▼ Below ${target}% target`}
            tone={onTarget ? 'good' : 'bad'} />
          <Stat label="Working from home" value={pct(o.wfhPct)} />
          <Stat label="Absence" value={pct(o.absencePct)} />
          <Stat label="Meeting the policy" value={pct(o.policyCompliancePct)} hint="of employees" />
          <Stat label="Late arrivals" value={pct(o.latePct)}
            hint={o.openIntegrityAlerts > 0 ? `${o.openIntegrityAlerts} awaiting review` : 'None awaiting review'}
            tone={o.openIntegrityAlerts > 0 ? 'attention' : undefined} />
        </StatGroup>
      )}
      {trend.data && <OrgTrendChart data={trend.data} targetPct={target} />}
      {trend.isError && <ErrorNote error={trend.error} />}
      {(teams.data || offices.data) && (
        <div className="grid gap-6 lg:grid-cols-3">
          {teams.data && <div className={`min-w-0 ${offices.data ? 'lg:col-span-2' : 'lg:col-span-3'}`}>
            <TeamComparison teams={teams.data} targetPct={target} /></div>}
          {offices.data && <div className={`min-w-0 ${teams.data ? '' : 'lg:col-span-3'}`}>
            <OfficeUtilisation offices={offices.data} /></div>}
        </div>
      )}
      {teams.isError && <ErrorNote error={teams.error} />}
      {offices.isError && <ErrorNote error={offices.error} />}
    </div>
  )
}
