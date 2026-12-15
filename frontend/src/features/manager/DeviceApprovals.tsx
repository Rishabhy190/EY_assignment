import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { deviceApi } from '../../api/endpoints'
import type { Device } from '../../api/types'
import { Avatar, Badge, Button, Card, EmptyState, ErrorNote } from '../../components/ui'
import { formatDateTime } from '../../lib/format'

// Keep the card compact; the rest is one click away.
const VISIBLE = 4

/** New or shared devices wait here. Approving one revokes the employee's previous device. */
export function DeviceApprovals({ teamId, devices, timeZone }: { teamId: string; devices: Device[]; timeZone?: string }) {
  const queryClient = useQueryClient()
  const [showAll, setShowAll] = useState(false)
  const visible = showAll ? devices : devices.slice(0, VISIBLE)
  const decide = useMutation({
    mutationFn: ({ id, approve }: { id: string; approve: boolean }) =>
      approve ? deviceApi.approve(id, 'Approved from team dashboard') : deviceApi.reject(id, 'Rejected from team dashboard'),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['team', teamId] }),
  })
  return (
    <Card flush title="Device approvals" subtitle="One approved device per person"
      action={devices.length > 0 && <Badge tone="neutral">{devices.length} waiting</Badge>}>
      {!devices.length ? <EmptyState>No devices waiting.</EmptyState> : (
        <ul className="divide-y divide-hairline">
          {visible.map((d) => (
            <li key={d.id} className="flex flex-wrap items-center gap-x-3 gap-y-2 px-5 py-3">
              <Avatar name={d.userName ?? '?'} size="sm" />
              <div className="min-w-[13rem] flex-1">
                <p className="truncate text-sm">
                  <span className="font-medium text-ink">{d.userName}</span>
                  <span className="text-ink-3"> · {d.label}</span>
                </p>
                <p className="mt-0.5 flex flex-wrap items-center gap-2 text-xs text-ink-3">
                  <span className="tabular">Registered {formatDateTime(d.createdAt, timeZone)}</span>
                  {d.sharedInstallation && (
                    <span title="This browser is already registered to another employee">
                      <Badge tone="warn"><span aria-hidden>!</span>Shared browser</Badge>
                    </span>
                  )}
                </p>
              </div>
              <div className="ml-auto flex gap-2">
                <Button size="sm" variant="danger" onClick={() => decide.mutate({ id: d.id, approve: false })} disabled={decide.isPending}>Reject</Button>
                <Button size="sm" variant="secondary" onClick={() => decide.mutate({ id: d.id, approve: true })} disabled={decide.isPending}>Approve</Button>
              </div>
            </li>
          ))}
        </ul>
      )}
      {devices.length > VISIBLE && (
        <div className="border-t border-hairline px-5 py-2.5">
          <button type="button" onClick={() => setShowAll(!showAll)} aria-expanded={showAll}
            className="text-[13px] font-medium text-ink-2 hover:text-ink">
            {showAll ? 'Show fewer' : `Show ${devices.length - VISIBLE} more`}
          </button>
        </div>
      )}
      {decide.isError && <div className="px-5 pb-4"><ErrorNote error={decide.error} /></div>}
    </Card>
  )
}
