import { useMutation, useQueryClient } from '@tanstack/react-query'
import { deviceApi } from '../../api/endpoints'
import type { Device } from '../../api/types'
import { Badge, Button, Card, EmptyState, ErrorNote } from '../../components/ui'
import { formatDateTime } from '../../lib/format'

/** New or shared devices wait here. Approving one revokes the employee's previous device. */
export function DeviceApprovals({ teamId, devices }: { teamId: string; devices: Device[] }) {
  const queryClient = useQueryClient()
  const decide = useMutation({
    mutationFn: ({ id, approve }: { id: string; approve: boolean }) =>
      approve ? deviceApi.approve(id, 'Approved from team dashboard') : deviceApi.reject(id, 'Rejected from team dashboard'),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['team', teamId] }),
  })
  return (
    <Card title="Device approvals" subtitle="Attendance only counts from one approved device per person">
      {!devices.length ? <EmptyState>No devices waiting.</EmptyState> : (
        <ul className="divide-y divide-hairline">
          {devices.map((d) => (
            <li key={d.id} className="flex flex-wrap items-center gap-3 py-3">
              <div className="min-w-0 flex-1">
                <p className="font-medium">{d.userName} <span className="font-normal text-ink-2">· {d.label}</span></p>
                <p className="text-xs text-ink-2">Registered {formatDateTime(d.createdAt)}</p>
                {d.sharedInstallation && (
                  <Badge className="mt-1 bg-red-50 text-red-800 ring-red-200">
                    ! Same browser already used by another employee
                  </Badge>
                )}
              </div>
              <Button onClick={() => decide.mutate({ id: d.id, approve: true })} disabled={decide.isPending}>Approve</Button>
              <Button variant="danger" onClick={() => decide.mutate({ id: d.id, approve: false })} disabled={decide.isPending}>Reject</Button>
            </li>
          ))}
        </ul>
      )}
      {decide.isError && <ErrorNote error={decide.error} />}
    </Card>
  )
}
