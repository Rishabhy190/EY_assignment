import { useState, type FormEvent } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { homePathFor, useAuth } from './AuthProvider'

const DEMO_ACCOUNTS = [
  { label: 'Employee', email: 'rahul.sharma@hybridtrack.dev', hint: 'Check in, WFH, history' },
  { label: 'Manager', email: 'vikram.mehta@hybridtrack.dev', hint: 'Team board, outliers, reviews' },
  { label: 'Leadership', email: 'ananya.rao@hybridtrack.dev', hint: 'Trends and team comparison' },
]

export function LoginPage() {
  const { login, user, status } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (status === 'authenticated' && user) return <Navigate to={homePathFor(user.role)} replace />

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const signedIn = await login(email, password)
      navigate(homePathFor(signedIn.role), { replace: true })
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not reach the server')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center px-4 py-10">
      <div className="w-full max-w-md">
        <div className="mb-8 flex items-center gap-3">
          <img src="/favicon.svg" alt="" className="h-10 w-10" />
          <div>
            <h1 className="text-xl font-semibold">HybridTrack</h1>
            <p className="text-sm text-ink-2">Hybrid-work attendance, verified automatically</p>
          </div>
        </div>

        <form onSubmit={submit} className="space-y-4 rounded-xl border border-hairline bg-surface p-6 shadow-sm">
          <div>
            <label htmlFor="email" className="mb-1 block text-sm font-medium">Work email</label>
            <input id="email" type="email" autoComplete="username" required value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-lg border border-hairline px-3 py-2 outline-none focus:border-brand focus:ring-2 focus:ring-brand/20" />
          </div>
          <div>
            <label htmlFor="password" className="mb-1 block text-sm font-medium">Password</label>
            <input id="password" type="password" autoComplete="current-password" required value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-lg border border-hairline px-3 py-2 outline-none focus:border-brand focus:ring-2 focus:ring-brand/20" />
          </div>
          {error && <p role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800">{error}</p>}
          <button type="submit" disabled={busy}
            className="w-full rounded-lg bg-brand px-4 py-2.5 font-medium text-white hover:bg-brand-600 disabled:opacity-60">
            {busy ? 'Signing in…' : 'Sign in'}
          </button>
        </form>

        <div className="mt-6 rounded-xl border border-dashed border-hairline bg-surface/60 p-4">
          <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-ink-2">Demo accounts · password Demo@1234</p>
          <ul className="space-y-1.5">
            {DEMO_ACCOUNTS.map((a) => (
              <li key={a.email}>
                <button type="button" onClick={() => { setEmail(a.email); setPassword('Demo@1234') }}
                  className="w-full rounded-lg px-2 py-1.5 text-left text-sm hover:bg-brand-50">
                  <span className="font-medium">{a.label}</span>
                  <span className="text-ink-2"> · {a.email}</span>
                  <span className="block text-xs text-ink-2">{a.hint}</span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      </div>
    </div>
  )
}
