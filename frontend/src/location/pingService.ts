/**
 * One attendance ping = fresh server challenge + current position + device signature.
 *
 * The client never decides presence: it reports what it sees, and the server checks the geofence,
 * the network the request came from, the signature, the nonce and plausibility before deciding.
 */
import { attendanceApi } from '../api/endpoints'
import type { PingAction, PingResult } from '../api/types'
import type { DeviceIdentity } from '../device/deviceKey'

export interface Position {
  latitude: number
  longitude: number
  accuracyM: number
}

export async function sendPing(identity: DeviceIdentity, action: PingAction, position: Position): Promise<PingResult> {
  const { nonce } = await attendanceApi.challenge()
  // The signature covers these exact bytes; the server parses the same string it verifies.
  const body = JSON.stringify({
    action,
    nonce,
    deviceId: identity.device.id,
    latitude: position.latitude,
    longitude: position.longitude,
    accuracyM: Math.round(position.accuracyM * 10) / 10,
    clientTimestamp: Date.now(),
  })
  const signature = await identity.sign(body)
  return attendanceApi.ping(body, signature)
}

export function readGpsPosition(): Promise<Position> {
  return new Promise((resolve, reject) => {
    if (!('geolocation' in navigator)) {
      reject(new Error('This browser cannot share its location.'))
      return
    }
    navigator.geolocation.getCurrentPosition(
      (p) => resolve({ latitude: p.coords.latitude, longitude: p.coords.longitude, accuracyM: p.coords.accuracy }),
      (error) => reject(new Error(error.code === error.PERMISSION_DENIED
        ? 'Location permission is off. Allow location for this site to record attendance.'
        : 'Could not read your location. Try again in a moment.')),
      { enableHighAccuracy: true, timeout: 15_000, maximumAge: 30_000 },
    )
  })
}
