/**
 * Device binding.
 *
 * Each browser holds an ECDSA P-256 key pair per user. The private key is generated with
 * `extractable: false`, so page scripts, devtools and "export" can use it to sign but can never read
 * its bytes. It cannot be copied to a colleague's phone. The CryptoKey object is kept in IndexedDB;
 * the backend stores only the public key, and that key must be approved before it counts.
 *
 * Every attendance ping is signed over its exact JSON bytes, so a replayed, edited or forged request
 * fails verification on the server.
 */
import { get, set } from 'idb-keyval'
import { deviceApi } from '../api/endpoints'
import type { Device } from '../api/types'

const INSTALLATION_KEY = 'ht-installation-id'
const ALGORITHM: EcKeyGenParams = { name: 'ECDSA', namedCurve: 'P-256' }

/** A random id for this browser installation, shared by all users of it (detects shared devices). */
function installationId(): string {
  let id = localStorage.getItem(INSTALLATION_KEY)
  if (!id) {
    id = crypto.randomUUID()
    localStorage.setItem(INSTALLATION_KEY, id)
  }
  return id
}

async function keyPairFor(userId: string): Promise<CryptoKeyPair> {
  const storageKey = `ht-device-key:${userId}`
  const existing = await get<CryptoKeyPair>(storageKey)
  if (existing) return existing
  const pair = await crypto.subtle.generateKey(ALGORITHM, false, ['sign', 'verify'])
  await set(storageKey, pair)
  return pair
}

function toBase64(buffer: ArrayBuffer): string {
  return btoa(String.fromCharCode(...new Uint8Array(buffer)))
}

function deviceLabel(): string {
  const ua = navigator.userAgent
  const browser = /Edg\//.test(ua) ? 'Edge' : /Chrome\//.test(ua) ? 'Chrome' : /Firefox\//.test(ua) ? 'Firefox'
    : /Safari\//.test(ua) ? 'Safari' : 'Browser'
  const os = /iPhone|iPad/.test(ua) ? 'iOS' : /Android/.test(ua) ? 'Android' : /Mac OS X/.test(ua) ? 'macOS'
    : /Windows/.test(ua) ? 'Windows' : /Linux/.test(ua) ? 'Linux' : 'unknown OS'
  return `${browser} on ${os}`
}

export interface DeviceIdentity {
  device: Device
  sign: (payload: string) => Promise<string>
}

/**
 * Makes sure this browser's key is registered for the user. Registration is idempotent: the same
 * public key returns the same device, so this is safe to call on every page load.
 */
export async function ensureDevice(userId: string): Promise<DeviceIdentity> {
  if (!window.isSecureContext || !crypto.subtle) {
    throw new Error('Attendance needs a secure (HTTPS) connection for device keys.')
  }
  const pair = await keyPairFor(userId)
  const spki = await crypto.subtle.exportKey('spki', pair.publicKey)
  const device = await deviceApi.register(toBase64(spki), installationId(), deviceLabel())

  const sign = async (payload: string) => {
    const signature = await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, pair.privateKey,
      new TextEncoder().encode(payload))
    return toBase64(signature) // raw r||s (IEEE P1363), verified server-side with SHA256withECDSAinP1363Format
  }
  return { device, sign }
}
