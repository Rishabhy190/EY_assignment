/**
 * Thin fetch wrapper.
 *
 * - The access token lives only in memory (never localStorage), so a persistent XSS foothold cannot
 *   read it. On page load the session is restored through the HttpOnly refresh cookie.
 * - A 401 triggers one silent refresh (single-flight, shared by concurrent requests) and a retry.
 * - Errors are RFC 7807 problem+json; `ApiError.code` is the stable machine-readable code.
 */
import type { TokenResponse } from './types'

const BASE = '/api/v1'

let accessToken: string | null = null
let refreshInFlight: Promise<TokenResponse | null> | null = null
let simulatedIp: string | null = null
const sessionListeners = new Set<(session: TokenResponse | null) => void>()

export class ApiError extends Error {
  readonly status: number
  readonly code: string

  constructor(status: number, code: string, message: string) {
    super(message)
    this.status = status
    this.code = code
  }
}

export function setSession(session: TokenResponse | null) {
  accessToken = session?.accessToken ?? null
  sessionListeners.forEach((listener) => listener(session))
}

export function onSessionChange(listener: (session: TokenResponse | null) => void) {
  sessionListeners.add(listener)
  return () => sessionListeners.delete(listener)
}

/** Demo mode only: the backend honours this header solely when its demo profile is active. */
export function setSimulatedIp(ip: string | null) {
  simulatedIp = ip
}

interface RequestOptions {
  method?: string
  json?: unknown
  /** Pre-serialised body (signed pings: the signature covers these exact bytes). */
  rawBody?: string
  headers?: Record<string, string>
  retryOn401?: boolean
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', json, rawBody, headers = {}, retryOn401 = true } = options
  const finalHeaders: Record<string, string> = { ...headers }
  if (accessToken) finalHeaders.Authorization = `Bearer ${accessToken}`
  if (simulatedIp) finalHeaders['X-Demo-Client-Ip'] = simulatedIp
  let body: string | undefined = rawBody
  if (json !== undefined) body = JSON.stringify(json)
  if (body !== undefined) finalHeaders['Content-Type'] = 'application/json'

  const response = await fetch(BASE + path, { method, headers: finalHeaders, body, credentials: 'same-origin' })

  if (response.status === 401 && retryOn401 && !path.startsWith('/auth/')) {
    const refreshed = await refreshSession()
    if (refreshed) return api<T>(path, { ...options, retryOn401: false })
  }
  if (!response.ok) throw await toApiError(response)
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

/** Exchanges the refresh cookie for a new access token. Concurrent callers share one request. */
export function refreshSession(): Promise<TokenResponse | null> {
  if (!refreshInFlight) {
    refreshInFlight = fetch(`${BASE}/auth/refresh`, { method: 'POST', credentials: 'same-origin' })
      .then(async (response) => {
        const session = response.ok ? ((await response.json()) as TokenResponse) : null
        setSession(session)
        return session
      })
      .catch(() => {
        setSession(null)
        return null
      })
      .finally(() => {
        refreshInFlight = null
      })
  }
  return refreshInFlight
}

async function toApiError(response: Response): Promise<ApiError> {
  try {
    const problem = await response.json()
    return new ApiError(response.status, problem.code ?? 'ERROR', problem.detail ?? response.statusText)
  } catch {
    return new ApiError(response.status, 'ERROR', response.statusText || 'Request failed')
  }
}
