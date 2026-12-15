import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { deviceApi, managerApi, profileApi } from '../../api/endpoints'
import { EmptyState, ErrorNote, PageHeader, Select, Spinner, Stat, StatGroup } from '../../components/ui'
import type { TeamRef } from '../../api/types'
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
  const [picked, setPicked] = useState<string>()
  const teamId = picked ?? teams[0]?.id

  if (me.isPending) return <Spinner />
  if (me.isError) return <ErrorNote error={me.error} />
  if (!teams.length) return <><PageHeader title="My team" /><EmptyState>You do not manage a team yet.</EmptyState></>

  return teamId ? <TeamDashboard teamId={teamId} teams={teams} onTeamChange={setPicked} timeZone={me.data.homeOffice.timezone} /> : <PageHeader title="My team" />
}

function TeamDashboard({ teamId, teams, onTeamChange, timeZone }: {
  teamId: string; teams: TeamRef[]; onTeamChange: (id: string) => void; timeZone?: string
}) {
  const [selected, setSelected] = useState<string | null>(null)
  const summary = useQuery({ queryKey: ['team', teamId, 'summary'], queryFn: () => managerApi.summary(teamId), refetchInterval: 60_000 })
  const alerts = useQuery({ queryKey: ['team', teamId, 'alerts'], queryFn: () => managerApi.alerts(teamId) })
  const devices = useQuery({ queryKey: ['team', teamId, 'devices'], queryFn: () => deviceApi.pendingForTeam(teamId) })
  const outliers = useQuery({ queryKey: ['team', teamId, 'outliers'], queryFn: () => managerApi.outliers(teamId) })
  const trend = useQuery({ queryKey: ['team', teamId, 'trend'], queryFn: () => managerApi.trend(teamId) })
  const members = useQuery({ queryKey: ['team', teamId, 'members'], queryFn: () => managerApi.members(teamId) })

  const s = summary.data
  return (
    <>
      <PageHeader title="My team" subtitle="Today’s status, decisions waiting on you, and who stands out"
        meta={s ? `${s.teamName} · ${formatDay(s.date)} · ${s.members} members` : undefined}
        action={teams.length > 1 && (
          <Select value={teamId} onChange={(e) => onTeamChange(e.target.value)} aria-label="Team">
            {teams.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
          </Select>
        )} />

      <div className="space-y-6">
        {summary.isError && <ErrorNote error={summary.error} />}
        {s && (
          <StatGroup columns={6}>
            <Stat label="In office" value={s.wfo} />
            <Stat label="Working from home" value={s.wfh} />
            <Stat label="Pending review" value={s.pendingReview} />
            <Stat label="Not checked in" value={s.notCheckedIn} hint={s.absent ? `${s.absent} marked absent` : undefined} />
            <Stat label="Late today" value={s.late} />
            <Stat label="Open reviews" value={s.openIntegrityAlerts}
              hint={s.openIntegrityAlerts ? '! Needs your decision' : '✓ All clear'}
              tone={s.openIntegrityAlerts ? 'attention' : 'good'} />
          </StatGroup>
        )}

        <div className="grid items-start gap-6 lg:grid-cols-2">
          {alerts.data ? <ReviewQueue teamId={teamId} alerts={alerts.data} timeZone={timeZone} /> : alerts.isError ? <ErrorNote error={alerts.error} /> : <Spinner />}
          {devices.data && <DeviceApprovals teamId={teamId} devices={devices.data} timeZone={timeZone} />}
        </div>

        <div className="grid items-start gap-6 lg:grid-cols-2">
          {s && <TodayBoard summary={s} onSelect={setSelected} timeZone={timeZone} />}
          {outliers.data && <OutlierList data={outliers.data} onSelect={setSelected} />}
        </div>

        {trend.data && <TeamTrendChart data={trend.data} />}

        {members.data && <MembersTable members={members.data.members} onSelect={setSelected} />}

        {selected && <MemberDrawer teamId={teamId} userId={selected} timeZone={timeZone} onClose={() => setSelected(null)} />}
      </div>
    </>
  )
}
