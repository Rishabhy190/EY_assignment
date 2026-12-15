import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { managerApi } from '../../api/endpoints'
import type { IntegrityAlert } from '../../api/types'
import { Avatar, Badge, Button, Card, Disclosure, EmptyState, ErrorNote, INPUT, SignalChips } from '../../components/ui'
import { formatDateTime } from '../../lib/format'

/**
 * Flagged check-ins. Nothing is credited or punished automatically: the manager reads the plain-language
 * reasons and decides. Approving credits the office day; rejecting discards it. A note is mandatory
 * and the decision is audited.
 */
export function ReviewQueue({ teamId, alerts, timeZone }: { teamId: string; alerts: IntegrityAlert[]; timeZone?: string }) {
  const open = alerts.filter((a) => a.status === 'OPEN')
  const recent = alerts.filter((a) => a.status !== 'OPEN').slice(0, 5)
  return (
    <Card flush title="Check-ins to review" subtitle="Weak or conflicting evidence of office presence"
      action={open.length > 0 && <Badge tone="warn">{open.length} open</Badge>}
      footer={recent.length > 0 && (
        <Disclosure summary={`Recently decided (${recent.length})`}>
          <ul className="divide-y divide-hairline">
            {recent.map((a) => (
              <li key={a.id} className="py-2 first:pt-0 last:pb-0">
                <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
                  <span className="font-medium text-ink">{a.userName}</span>
                  <span className="text-xs text-ink-3">{formatDateTime(a.createdAt, timeZone)}</span>
                  <span className="ml-auto">
                    <Badge tone={a.status === 'APPROVED' ? 'good' : 'bad'}>
                      {a.status === 'APPROVED' ? '✓ Approved' : '✕ Rejected'}
                    </Badge>
                  </span>
                </div>
                {a.resolutionNote && <p className="mt-0.5 text-xs text-ink-3">“{a.resolutionNote}” · {a.resolvedByName}</p>}
              </li>
            ))}
          </ul>
        </Disclosure>
      )}>
      {open.length ? (
        <ul className="divide-y divide-hairline">{open.map((a) => <AlertItem key={a.id} alert={a} teamId={teamId} timeZone={timeZone} />)}</ul>
      ) : <EmptyState>No check-ins waiting.</EmptyState>}
    </Card>
  )
}

function AlertItem({ alert, teamId, timeZone }: { alert: IntegrityAlert; teamId: string; timeZone?: string }) {
  const [note, setNote] = useState('')
  const queryClient = useQueryClient()
  const resolve = useMutation({
    mutationFn: (decision: 'APPROVE' | 'REJECT') => managerApi.resolveAlert(alert.id, decision, note.trim()),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['team', teamId] }),
  })
  const noteMissing = note.trim().length === 0
  return (
    <li className="px-5 py-4">
      <div className="flex items-center gap-2.5">
        <Avatar name={alert.userName} size="sm" />
        <p className="min-w-0 flex-1 truncate text-sm font-medium text-ink">{alert.userName}</p>
        <span className="shrink-0 text-xs text-ink-3 tabular">{formatDateTime(alert.createdAt, timeZone)}</span>
      </div>
      <div className="mt-2 sm:pl-8.5">
        <SignalChips signals={alert.signals} />
        <ul className="mt-1.5 space-y-0.5 text-[13px] text-ink-2">
          {alert.reasons.map((r) => <li key={r}>{r}</li>)}
        </ul>
        <input value={note} onChange={(e) => setNote(e.target.value)} maxLength={500}
          placeholder="Decision note (required)"
          title="e.g. “confirmed at the morning stand-up”. Decisions are audited."
          aria-label={`Decision note for ${alert.userName}`}
          className={`${INPUT} mt-3`} />
        <div className="mt-2 flex justify-end gap-2">
          <Button size="sm" variant="danger" onClick={() => resolve.mutate('REJECT')} disabled={noteMissing || resolve.isPending}>Reject</Button>
          <Button size="sm" onClick={() => resolve.mutate('APPROVE')} disabled={noteMissing || resolve.isPending}>Approve</Button>
        </div>
        {resolve.isError && <div className="mt-2"><ErrorNote error={resolve.error} /></div>}
      </div>
    </li>
  )
}
