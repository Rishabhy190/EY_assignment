import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { managerApi } from '../../api/endpoints'
import type { IntegrityAlert } from '../../api/types'
import { Badge, Button, Card, EmptyState, ErrorNote, SignalChips } from '../../components/ui'
import { formatDateTime } from '../../lib/format'

/**
 * Flagged check-ins. Nothing is credited or punished automatically: the manager reads the plain-language
 * reasons and decides. Approving credits the office day; rejecting discards it. A note is mandatory
 * and the decision is audited.
 */
export function ReviewQueue({ teamId, alerts }: { teamId: string; alerts: IntegrityAlert[] }) {
  const open = alerts.filter((a) => a.status === 'OPEN')
  const recent = alerts.filter((a) => a.status !== 'OPEN').slice(0, 5)
  return (
    <Card title="Check-ins to review" subtitle="Weak or contradictory evidence of office presence">
      {open.length ? (
        <ul className="space-y-3">{open.map((a) => <AlertItem key={a.id} alert={a} teamId={teamId} />)}</ul>
      ) : <EmptyState>Nothing to review. Every check-in had enough evidence.</EmptyState>}
      {recent.length > 0 && (
        <details className="mt-4 text-sm">
          <summary className="cursor-pointer text-ink-2">Recently decided ({recent.length})</summary>
          <ul className="mt-2 divide-y divide-hairline">
            {recent.map((a) => (
              <li key={a.id} className="flex flex-wrap items-center gap-2 py-2">
                <span className="font-medium">{a.userName}</span>
                <span className="text-ink-2">{formatDateTime(a.createdAt)}</span>
                <Badge className={a.status === 'APPROVED' ? 'bg-green-50 text-green-800 ring-green-200' : 'bg-red-50 text-red-800 ring-red-200'}>
                  {a.status === 'APPROVED' ? '✓ Approved' : '✕ Rejected'}
                </Badge>
                {a.resolutionNote && <span className="w-full text-xs text-ink-2">“{a.resolutionNote}” · {a.resolvedByName}</span>}
              </li>
            ))}
          </ul>
        </details>
      )}
    </Card>
  )
}

function AlertItem({ alert, teamId }: { alert: IntegrityAlert; teamId: string }) {
  const [note, setNote] = useState('')
  const queryClient = useQueryClient()
  const resolve = useMutation({
    mutationFn: (decision: 'APPROVE' | 'REJECT') => managerApi.resolveAlert(alert.id, decision, note.trim()),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['team', teamId] }),
  })
  const noteMissing = note.trim().length === 0
  return (
    <li className="rounded-lg border border-hairline p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-medium">{alert.userName}</p>
        <span className="text-xs text-ink-2">{formatDateTime(alert.createdAt)}</span>
      </div>
      <div className="mt-1"><SignalChips signals={alert.signals} /></div>
      <ul className="mt-2 list-disc space-y-0.5 pl-5 text-sm text-ink-2">
        {alert.reasons.map((r) => <li key={r}>{r}</li>)}
      </ul>
      <div className="mt-3 flex flex-wrap items-center gap-2">
        <input value={note} onChange={(e) => setNote(e.target.value)} maxLength={500}
          placeholder="Decision note (required), e.g. “confirmed at the morning stand-up”"
          aria-label={`Decision note for ${alert.userName}`}
          className="min-w-0 flex-1 rounded-lg border border-hairline px-3 py-2 text-sm focus:border-brand focus:outline-none" />
        <Button onClick={() => resolve.mutate('APPROVE')} disabled={noteMissing || resolve.isPending}>Approve</Button>
        <Button variant="danger" onClick={() => resolve.mutate('REJECT')} disabled={noteMissing || resolve.isPending}>Reject</Button>
      </div>
      {resolve.isError && <div className="mt-2"><ErrorNote error={resolve.error} /></div>}
    </li>
  )
}
