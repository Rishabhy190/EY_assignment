import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQuery } from '@tanstack/react-query'
import { setSimulatedIp } from '../../api/client'
import { demoApi } from '../../api/endpoints'
import type { Scenario } from '../../api/types'
import { useAuth } from '../../auth/AuthProvider'

/**
 * Demo-only location/network simulation. Demo mode is detected by asking the backend for scenarios:
 * the endpoint exists only when the server runs with the demo profile. When a scenario is active, the
 * location hook uses its coordinates and every request carries its simulated client IP.
 */
interface SimulatorValue {
  demoMode: boolean
  scenarios: Scenario[]
  active: Scenario | null
  setActive: (scenario: Scenario | null) => void
}

const SimulatorContext = createContext<SimulatorValue>({ demoMode: false, scenarios: [], active: null, setActive: () => {} })

export function SimulatorProvider({ children }: { children: ReactNode }) {
  const { status } = useAuth()
  const { data } = useQuery({
    queryKey: ['demo-scenarios'],
    queryFn: demoApi.scenarios,
    enabled: status === 'authenticated',
    retry: false,
    staleTime: Infinity,
  })
  const [active, setActive] = useState<Scenario | null>(null)

  // Drop the scenario on sign-out so a simulated IP never carries over to the next login.
  // Adjusted during render (not in an effect) so no request goes out with the stale IP.
  const [seenStatus, setSeenStatus] = useState(status)
  if (status !== seenStatus) {
    setSeenStatus(status)
    if (status !== 'authenticated') setActive(null)
  }

  useEffect(() => {
    setSimulatedIp(active?.clientIp ?? null)
  }, [active])

  const value = useMemo(() => ({ demoMode: !!data, scenarios: data ?? [], active, setActive }), [data, active])
  return <SimulatorContext.Provider value={value}>{children}</SimulatorContext.Provider>
}

export function useSimulator() {
  return useContext(SimulatorContext)
}
