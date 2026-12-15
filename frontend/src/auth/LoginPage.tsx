import { useState, type FormEvent } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { INPUT } from '../components/ui'
import { homePathFor, useAuth } from './AuthProvider'

const DEMO_PASSWORD = 'Demo@1234'

const DEMO_ACCOUNTS = [
  { label: 'Employee', email: 'rahul.sharma@hybridtrack.dev', hint: 'Check in, WFH, history' },
  { label: 'Manager', email: 'vikram.mehta@hybridtrack.dev', hint: 'Team board, outliers, reviews' },
  { label: 'Leadership', email: 'ananya.rao@hybridtrack.dev', hint: 'Trends and team comparison' },
]

const FEATURES = [
  { title: 'Automatic check-in', body: 'Geofenced office presence, confirmed against the office network.' },
  { title: 'Tamper-resistant', body: 'Every ping is device-signed, replay-protected and plausibility-checked.' },
  { title: 'Role-based dashboards', body: 'Employees, managers and leadership each see only what they need.' },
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
    <div className="flex min-h-screen flex-col lg:flex-row-reverse">
      {/* Sign-in (first on phone, right on desktop) */}
      <main className="flex flex-1 items-center justify-center bg-surface px-5 py-10 sm:px-8 lg:py-16">
        <div className="w-full max-w-sm">
          <div className="mb-8 flex items-center gap-2.5 lg:hidden">
            <img src="/favicon.svg" alt="" className="h-8 w-8" />
            <span>
              <span className="block text-[15px] font-semibold leading-tight tracking-tight">HybridTrack</span>
              <span className="block text-xs text-ink-3">Hybrid-work attendance, verified automatically</span>
            </span>
          </div>

          <h1 className="text-[22px] font-semibold tracking-tight text-ink">Sign in</h1>
          <p className="mt-1 text-sm text-ink-3">Use your work account to continue.</p>

          <form onSubmit={submit} className="mt-8 space-y-4">
            <div>
              <label htmlFor="email" className="mb-1.5 block text-[13px] font-medium text-ink-2">Work email</label>
              <input id="email" type="email" autoComplete="username" required value={email}
                placeholder="name@company.com" onChange={(e) => setEmail(e.target.value)} className={`${INPUT} h-10`} />
            </div>
            <div>
              <label htmlFor="password" className="mb-1.5 block text-[13px] font-medium text-ink-2">Password</label>
              <input id="password" type="password" autoComplete="current-password" required value={password}
                onChange={(e) => setPassword(e.target.value)} className={`${INPUT} h-10`} />
            </div>
            {error && <p role="alert" className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800">{error}</p>}
            <button type="submit" disabled={busy}
              className="h-10 w-full rounded-lg bg-brand text-sm font-medium text-white shadow-card transition-colors hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-60">
              {busy ? 'Signing in…' : 'Sign in'}
            </button>
          </form>

          <section aria-labelledby="demo-heading" className="mt-10 border-t border-hairline pt-6">
            <div className="mb-3 flex items-baseline justify-between gap-3">
              <h2 id="demo-heading" className="text-[13px] font-medium text-ink">Demo accounts</h2>
              <p className="text-xs text-ink-3">Password <code className="rounded bg-gray-100 px-1 py-0.5 font-mono text-[11px] text-ink-2">{DEMO_PASSWORD}</code></p>
            </div>
            <ul className="divide-y divide-hairline overflow-hidden rounded-lg border border-hairline">
              {DEMO_ACCOUNTS.map((a) => (
                <li key={a.email}>
                  <button type="button" title={a.hint} onClick={() => { setEmail(a.email); setPassword(DEMO_PASSWORD) }}
                    className="group flex w-full items-center justify-between gap-3 px-3 py-2.5 text-left transition-colors hover:bg-subtle">
                    <span className="min-w-0">
                      <span className="block text-sm font-medium text-ink">{a.label}</span>
                      <span className="block truncate text-xs text-ink-3">{a.email}</span>
                    </span>
                    <span className="shrink-0 text-xs font-medium text-ink-3 group-hover:text-brand">Use</span>
                  </button>
                </li>
              ))}
            </ul>
          </section>
        </div>
      </main>

      {/* Brand panel (desktop only) */}
      <aside className="relative hidden overflow-hidden border-r border-hairline bg-brand-50 lg:flex lg:w-[46%] lg:flex-col lg:justify-between lg:p-12 xl:p-16">
        <div aria-hidden className="pointer-events-none absolute -right-32 -top-32 h-96 w-96 rounded-full bg-brand-100/70" />
        <div aria-hidden className="pointer-events-none absolute -bottom-40 -left-24 h-96 w-96 rounded-full bg-brand-100/50" />

        <div className="relative flex items-center gap-2.5">
          <img src="/favicon.svg" alt="" className="h-9 w-9" />
          <span className="text-base font-semibold tracking-tight text-ink">HybridTrack</span>
        </div>

        <div className="relative max-w-md">
          <p className="text-[28px] font-semibold leading-tight tracking-tight text-ink">
            Hybrid-work attendance, verified automatically.
          </p>
          <ul className="mt-10 space-y-6">
            {FEATURES.map((f) => (
              <li key={f.title} className="flex gap-3.5">
                <span aria-hidden className="mt-0.5 inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-brand text-white">
                  <svg viewBox="0 0 16 16" className="h-3 w-3"><path d="M4 8.5l2.5 2.5L12 5.5" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" /></svg>
                </span>
                <span>
                  <span className="block text-sm font-medium text-ink">{f.title}</span>
                  <span className="mt-0.5 block text-sm text-ink-2">{f.body}</span>
                </span>
              </li>
            ))}
          </ul>
        </div>

        <p className="relative text-xs text-ink-3">Leadership sees aggregates only — never an individual's records.</p>
      </aside>
    </div>
  )
}
