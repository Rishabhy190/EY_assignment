// Small shared UI building blocks. Plain Tailwind; no component library.
import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { dayStatus, SEVERITY, SIGNAL_LABELS, TRUST } from '../lib/status'
import type { TrustLevel } from '../api/types'

export function Card({ title, subtitle, action, children, className = '' }: {
  title?: ReactNode; subtitle?: ReactNode; action?: ReactNode; children: ReactNode; className?: string
}) {
  return (
    <section className={`rounded-xl border border-hairline bg-surface p-4 shadow-sm sm:p-5 ${className}`}>
      {(title || action) && (
        <header className="mb-4 flex items-start justify-between gap-3">
          <div>
            {title && <h2 className="text-base font-semibold">{title}</h2>}
            {subtitle && <p className="mt-0.5 text-sm text-ink-2">{subtitle}</p>}
          </div>
          {action}
        </header>
      )}
      {children}
    </section>
  )
}

export function StatTile({ label, value, hint, tone }: {
  label: string; value: ReactNode; hint?: ReactNode; tone?: 'good' | 'bad'
}) {
  const toneClass = tone === 'good' ? 'text-good-ink' : tone === 'bad' ? 'text-red-700' : 'text-ink-2'
  return (
    <div className="rounded-xl border border-hairline bg-surface p-4 shadow-sm">
      <p className="text-sm text-ink-2">{label}</p>
      <p className="mt-1 text-2xl font-semibold">{value}</p>
      {hint && <p className={`mt-1 text-xs ${toneClass}`}>{hint}</p>}
    </div>
  )
}

export function Badge({ className, children }: { className: string; children: ReactNode }) {
  return (
    <span className={`inline-flex items-center gap-1 whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${className}`}>
      {children}
    </span>
  )
}

export function StatusBadge({ status }: { status: string }) {
  const s = dayStatus(status)
  return (
    <Badge className={s.badge}>
      <span aria-hidden className="h-2 w-2 rounded-full" style={{ background: s.color }} />
      {s.label}
    </Badge>
  )
}

export function TrustBadge({ level }: { level?: TrustLevel }) {
  if (!level) return null
  const t = TRUST[level]
  return <Badge className={t.badge}><span aria-hidden>{t.icon}</span>{t.label}</Badge>
}

export function SeverityBadge({ severity }: { severity: 'HIGH' | 'MEDIUM' }) {
  const s = SEVERITY[severity]
  return <Badge className={s.badge}><span aria-hidden>{s.icon}</span>{s.label}</Badge>
}

export function SignalChips({ signals }: { signals?: string[] }) {
  if (!signals?.length) return null
  return (
    <span className="inline-flex flex-wrap gap-1">
      {signals.map((s) => (
        <Badge key={s} className="bg-gray-50 text-gray-700 ring-gray-200">{SIGNAL_LABELS[s] ?? s}</Badge>
      ))}
    </span>
  )
}

export function Button({ children, variant = 'primary', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: 'primary' | 'secondary' | 'danger' | 'ghost'
}) {
  const styles = {
    primary: 'bg-brand text-white hover:bg-brand-600',
    secondary: 'border border-hairline bg-surface text-ink hover:bg-gray-50',
    danger: 'border border-red-200 bg-surface text-red-700 hover:bg-red-50',
    ghost: 'text-brand hover:bg-brand-50',
  }[variant]
  return (
    <button {...props}
      className={`inline-flex shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-lg px-3.5 py-2 text-sm font-medium transition disabled:cursor-not-allowed disabled:opacity-50 ${styles} ${props.className ?? ''}`}>
      {children}
    </button>
  )
}

export function Spinner({ label = 'Loading…' }: { label?: string }) {
  return (
    <div role="status" className="flex items-center justify-center gap-3 py-10 text-sm text-ink-2">
      <span className="h-5 w-5 animate-spin rounded-full border-2 border-hairline border-t-brand" />
      {label}
    </div>
  )
}

export function EmptyState({ children }: { children: ReactNode }) {
  return <p className="rounded-lg border border-dashed border-hairline px-4 py-6 text-center text-sm text-ink-2">{children}</p>
}

export function ErrorNote({ error }: { error: unknown }) {
  const message = error instanceof Error ? error.message : 'Something went wrong'
  return <p role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800">{message}</p>
}

export function PageHeader({ title, subtitle, action }: { title: string; subtitle?: ReactNode; action?: ReactNode }) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">{title}</h1>
        {subtitle && <p className="mt-1 text-sm text-ink-2">{subtitle}</p>}
      </div>
      {action}
    </div>
  )
}
