import { useEffect, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { deviceApi, managerApi, profileApi } from '../../api/endpoints'
import { EmptyState, ErrorNote, PageHeader, Spinner, StatTile } from '../../components/ui'
import { formatDay } from '../../lib/format'
import { DeviceApprovals } from './DeviceApprovals'
import { MemberDrawer } from './MemberDrawer'
import { MembersTable } from './MembersTable'
import { OutlierList } from './OutlierList'
import { ReviewQueue } from './ReviewQueue'
import { TeamTrendChart } from './TeamTrendChart'
import { TodayBoard } from './TodayBoard'

export function ManagerPage() {
  const me = useQuery({ queryKey: ['me', 'profile'], queryFn: profileApi.me })
  const teams = me.data?.managedTeams ?? []
  const [teamId, setTeamId] = useState<string>()
  useEffect(() => {
    if (!teamId && teams.length) setTeamId(teams[0].id)
  }, [teamId, teams])

  if (me.isPending) return <Spinner />
  if (me.isError) return <ErrorNote error={me.error} />
  if (!teams.length) return <><PageHeader title="My team" /><EmptyState>You do not manage a team yet.</EmptyState></>

  return (
    <>
      <PageHeader title="My team" subtitle="Today at a glance, what needs your decision, and who stands out"
        action={teams.length > 1 && (
          <select value={teamId} onChange={(e) => setTeamId(e.target.value)} aria-label="Team"
            className="rounded-lg border border-hairline bg-surface px-3 py-2 text-sm">
            {teams.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
          </select>
        )} />
      {teamId && <TeamDashboard teamId={teamId} />}
    </>
  )
}

function TeamDashboard({ teamId }: { teamId: string }) {
  const [selected, setSelected] = useState<string | null>(null)
  const summary = useQuery({ queryKey: ['team', teamId, 'summary'], queryFn: () => managerApi.summary(teamId), refetchInterval: 60_000 })
  const alerts = useQuery({ queryKey: ['team', teamId, 'alerts'], queryFn: () => managerApi.alerts(teamId) })
  const devices = useQuery({ queryKey: ['team', teamId, 'devices'], queryFn: () => deviceApi.pendingForTeam(teamId) })
  const outliers = useQuery({ queryKey: ['team', teamId, 'outliers'], queryFn: () => managerApi.outliers(teamId) })
  const trend = useQuery({ queryKey: ['team', teamId, 'trend'], queryFn: () => managerApi.trend(teamId) })
  const members = useQuery({ queryKey: ['team', teamId, 'members'], queryFn: () => managerApi.members(teamId) })

  const s = summary.data
  return (
    <div className="space-y-6">
      {summary.isError && <ErrorNote error={summary.error} />}
      {s && (
        <div>
          <p className="mb-2 text-sm text-ink-2">{s.teamName} · {formatDay(s.date)} · {s.members} members</p>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
            <StatTile label="In office" value={s.wfo} />
            <StatTile label="Working from home" value={s.wfh} />
            <StatTile label="Pending review" value={s.pendingReview} />
            <StatTile label="Not checked in" value={s.notCheckedIn} hint={s.absent ? `${s.absent} marked absent` : undefined} />
            <StatTile label="Late today" value={s.late} />
            <StatTile label="Open reviews" value={s.openIntegrityAlerts}
              hint={s.openIntegrityAlerts ? '! Needs your decision' : '✓ All clear'} tone={s.openIntegrityAlerts ? 'bad' : 'good'} />
          </div>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <div className="space-y-6">
          {alerts.data ? <ReviewQueue teamId={teamId} alerts={alerts.data} /> : alerts.isError ? <ErrorNote error={alerts.error} /> : <Spinner />}
          {s && <TodayBoard summary={s} onSelect={setSelected} />}
        </div>
        <div className="space-y-6">
          {devices.data && <DeviceApprovals teamId={teamId} devices={devices.data} />}
          {outliers.data && <OutlierList data={outliers.data} onSelect={setSelected} />}
        </div>
      </div>

      {trend.data && <TeamTrendChart data={trend.data} />}

      {members.data && <MembersTable members={members.data.members} onSelect={setSelected} />}

      {selected && <MemberDrawer teamId={teamId} userId={selected} onClose={() => setSelected(null)} />}
    </div>
  )
}
