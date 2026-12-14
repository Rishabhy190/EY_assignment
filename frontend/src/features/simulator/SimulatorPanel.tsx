import { useMutation, useQueryClient } from '@tanstack/react-query'
import { demoApi } from '../../api/endpoints'
import { Button, Card } from '../../components/ui'
import { useSimulator } from './SimulatorContext'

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
      title="Location simulator"
      subtitle="Demo mode: choose where you are and which network you are on. Each choice sends a real signed ping."
      action={<Button variant="secondary" onClick={() => reset.mutate()} disabled={reset.isPending}>Reset my day</Button>}
      className="border-dashed"
    >
      <p className="mb-3 text-xs text-ink-2">
        Scenarios run in real time against real rules: jumping between places kilometres apart within seconds is
        flagged as impossible travel, exactly as it would be for a spoofed phone. Use <strong>Reset my day</strong> to
        try each scenario from a clean start.
      </p>
      <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
        {scenarios.map((s) => {
          const selected = active?.id === s.id
          return (
            <button key={s.id} type="button" onClick={() => setActive(s)} aria-pressed={selected}
              className={`rounded-lg border p-3 text-left text-sm transition ${selected
                ? 'border-brand bg-brand-50 ring-1 ring-brand' : 'border-hairline hover:border-brand/50 hover:bg-gray-50'}`}>
              <span className="block font-medium">{s.title}</span>
              <span className="mt-1 block text-ink-2">{s.description}</span>
              <span className="mt-2 block text-xs text-ink-2">
                Network: {s.networkLabel} · GPS ±{s.accuracyM} m
              </span>
              <span className="mt-1 block text-xs font-medium text-ink">Expected: {s.expectedOutcome}</span>
            </button>
          )
        })}
      </div>
      <div className="mt-3 flex items-center justify-between text-xs text-ink-2">
        <span>{active ? `Simulating: ${active.title}` : 'Using this device’s real GPS and network.'}</span>
        {active && <Button variant="ghost" onClick={() => setActive(null)}>Use real location</Button>}
      </div>
    </Card>
  )
}
