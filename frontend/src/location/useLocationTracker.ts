/**
 * Automatic check-in / check-out.
 *
 * While the app is open and visible it sends a PRESENCE ping on open, whenever the tab becomes
 * visible again and every few minutes. The server turns those into check-in (inside the geofence),
 * heartbeat (still inside) and check-out (left the geofence). If pings stop, the end-of-day job
 * closes the session at the last verified time, so leaving early is never credited.
 *
 * Browsers do not allow reliable background geolocation for web apps, so tracking runs while the
 * app is open; a native wrapper would be the next step if always-on tracking were required.
 */
import { useCallback, useEffect, useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../api/client'
import type { PingAction, PingResult } from '../api/types'
import type { DeviceIdentity } from '../device/deviceKey'
import { useSimulator } from '../features/simulator/SimulatorContext'
import { readGpsPosition, sendPing, type Position } from './pingService'

const HEARTBEAT_MS = 5 * 60 * 1000

export interface TrackerState {
  busy: boolean
  lastResult: PingResult | null
  lastError: string | null
  lastPingAt: Date | null
  autoTracking: boolean
  setAutoTracking: (on: boolean) => void
  run: (action: PingAction) => Promise<void>
  clear: () => void
}

export function useLocationTracker(identity: DeviceIdentity | undefined): TrackerState {
  const queryClient = useQueryClient()
  const { active: scenario, demoMode } = useSimulator()
  const [busy, setBusy] = useState(false)
  const [lastResult, setLastResult] = useState<PingResult | null>(null)
  const [lastError, setLastError] = useState<string | null>(null)
  const [lastPingAt, setLastPingAt] = useState<Date | null>(null)
  const [autoTracking, setAutoTracking] = useState(true)
  const inFlight = useRef(false)

  const canPing = identity?.device.status === 'ACTIVE'

  const run = useCallback(async (action: PingAction) => {
    if (!identity || inFlight.current) return
    inFlight.current = true
    setBusy(true)
    try {
      const position: Position = scenario
        ? { latitude: scenario.latitude, longitude: scenario.longitude, accuracyM: scenario.accuracyM }
        : await readGpsPosition()
      const result = await sendPing(identity, action, position)
      setLastResult(result)
      setLastError(null)
    } catch (error) {
      setLastResult(null)
      setLastError(error instanceof ApiError || error instanceof Error ? error.message : 'Ping failed')
    } finally {
      setLastPingAt(new Date())
      inFlight.current = false
      setBusy(false)
      void queryClient.invalidateQueries({ queryKey: ['me', 'today'] })
      void queryClient.invalidateQueries({ queryKey: ['me', 'events'] })
      void queryClient.invalidateQueries({ queryKey: ['me', 'history'] })
    }
  }, [identity, scenario, queryClient])

  // Ping on open, on scenario change (demo), when the tab becomes visible and on a heartbeat.
  // In demo mode automatic pings follow the simulator only, so a reviewer's real location never
  // interferes with the scenario they are about to try.
  useEffect(() => {
    if (!autoTracking || !canPing || (demoMode && !scenario)) return
    const presence = () => {
      if (document.visibilityState === 'visible') void run('PRESENCE')
    }
    presence()
    const timer = window.setInterval(presence, HEARTBEAT_MS)
    document.addEventListener('visibilitychange', presence)
    return () => {
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', presence)
    }
  }, [autoTracking, canPing, demoMode, scenario, run])

  const clear = useCallback(() => {
    setLastResult(null)
    setLastError(null)
    setLastPingAt(null)
  }, [])

  return { busy, lastResult, lastError, lastPingAt, autoTracking, setAutoTracking, run, clear }
}
