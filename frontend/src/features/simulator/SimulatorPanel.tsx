import { useMutation, useQueryClient } from '@tanstack/react-query'
import { demoApi } from '../../api/endpoints'
import { Badge, Button, Card, Disclosure, type Tone } from '../../components/ui'
import { useSimulator } from './SimulatorContext'

/** Short, human label for a scenario's expected outcome (e.g. "PENDING_REVIEW (VPN_NETWORK)" -> Needs review). */
function outcomeBadge(expected: string): { label: string; tone: Tone } {
  const e = expected.toUpperCase()
  if (e.startsWith('REFUSED')) return { label: 'Refused', tone: 'bad' }
  if (e.includes('PENDING_REVIEW')) return { label: 'Needs review', tone: 'warn' }
  if (e.includes('WFH')) return { label: 'Home', tone: 'neutral' }
  if (e.includes('CHECKED_OUT')) return { label: 'Checked out', tone: 'neutral' }
  if (e.includes('CHECKED_IN')) return { label: 'Checked in', tone: 'good' }
  return { label: expected, tone: 'neutral' }
}

/**
 * Demo only. Lets a reviewer "stand" somewhere and "connect" from some network without travelling.
 * The ping path is the real one: only the reported coordinates and the client IP are simulated.
 */
export function SimulatorPanel({ onReset }: { onReset?: () => void }) {
  const { demoMode, scenarios, active, setActive } = useSimulator()
  const queryClient = useQueryClient()
  const reset = useMutation({
    mutationFn: demoApi.resetMyDay,
    onSuccess: () => {
      onReset?.()
      return queryClient.invalidateQueries({ queryKey: ['me'] })
    },
  })
  if (!demoMode) return null

  return (
    <Card
      flush
      title={<span className="flex items-center gap-2">Location simulator <Badge tone="brand">Demo</Badge></span>}
      subtitle="With automatic check-in on, each choice sends a real signed ping."
      action={<Button variant="secondary" size="sm" onClick={() => reset.mutate()} disabled={reset.isPending}>Reset my day</Button>}
      footer={
        <div className="flex min-h-8 items-center justify-between gap-3">
          <span className="min-w-0">{active ? 'Simulated location active' : 'Using this device’s real GPS and network'}</span>
          {active && <Button variant="ghost" size="sm" onClick={() => setActive(null)}>Use real location</Button>}
        </div>
      }
    >
      <ul className="divide-y divide-hairline">
        {scenarios.map((s) => {
          const selected = active?.id === s.id
          const outcome = outcomeBadge(s.expectedOutcome)
          return (
            <li key={s.id}>
              <button type="button" onClick={() => setActive(s)} aria-pressed={selected}
                title={`Expected: ${s.expectedOutcome}`}
                className={`flex w-full items-start gap-3 px-5 py-2.5 text-left text-sm transition-colors ${selected
                  ? 'bg-brand-50' : 'hover:bg-subtle'}`}>
                <span aria-hidden className={`mt-0.5 flex h-4 w-4 shrink-0 items-center justify-center rounded-full border ${selected
                  ? 'border-brand bg-brand' : 'border-hairline-strong bg-surface'}`}>
                  {selected && <span className="h-1.5 w-1.5 rounded-full bg-white" />}
                </span>
                <span className="min-w-0 flex-1">
                  <span className={`block ${selected ? 'font-medium text-ink' : 'text-ink-2'}`}>{s.title}</span>
                  {selected && (
                    <>
                      <span className="mt-1 block text-[13px] text-ink-2">{s.description}</span>
                      <span className="mt-1 block text-xs text-ink-3">
                        {s.networkLabel} · GPS ±{s.accuracyM} m · Expected {s.expectedOutcome}
                      </span>
                    </>
                  )}
                </span>
                <Badge tone={outcome.tone}>{outcome.label}</Badge>
              </button>
            </li>
          )
        })}
      </ul>
      <div className="border-t border-hairline px-5 py-3">
        <Disclosure summary="How the simulator works">
          <p className="text-[13px] text-ink-3">
            Scenarios run in real time against the real rules. Jumping between places kilometres apart within seconds
            is flagged as impossible travel, exactly as it would be for a spoofed phone. Use Reset my day to try each
            scenario from a clean start.
          </p>
        </Disclosure>
      </div>
    </Card>
  )
}
