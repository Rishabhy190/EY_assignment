// Shared UI building blocks: the whole visual language lives here. Plain Tailwind; no component library.
//
// Conventions every page follows:
//  - page = PageHeader, then sections separated by gap-6
//  - a section is a <Card>; its header (title + one-line subtitle + action) sits above a hairline
//  - numbers at a glance use <StatGroup> (one card, divided cells), not a row of separate boxes
//  - tables use the TABLE class map so every table looks the same
//  - secondary detail hides behind <Disclosure> instead of being printed in full
import type { ButtonHTMLAttributes, ReactNode, SelectHTMLAttributes } from 'react'
import { dayStatus, SEVERITY, SIGNAL_LABELS, TRUST } from '../lib/status'
import type { TrustLevel } from '../api/types'

// ------------------------------------------------------------------ layout

export function PageHeader({ title, subtitle, meta, action }: {
  title: string; subtitle?: ReactNode; meta?: ReactNode; action?: ReactNode
}) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
      <div className="min-w-0">
        {meta && <p className="mb-1 text-xs font-medium text-ink-3">{meta}</p>}
        <h1 className="text-[22px] font-semibold tracking-tight text-ink">{title}</h1>
        {subtitle && <p className="mt-1 max-w-2xl text-sm text-ink-3">{subtitle}</p>}
      </div>
      {action && <div className="flex items-center gap-2">{action}</div>}
    </div>
  )
}

/**
 * A section. With a title it gets a header row divided from the body by a hairline.
 * `flush` removes body padding (for tables and lists that run edge to edge).
 */
export function Card({ title, subtitle, action, children, footer, flush = false, className = '' }: {
  title?: ReactNode; subtitle?: ReactNode; action?: ReactNode; children: ReactNode
  footer?: ReactNode; flush?: boolean; className?: string
}) {
  return (
    <section className={`overflow-hidden rounded-xl border border-hairline bg-surface shadow-card ${className}`}>
      {(title || action) && (
        <header className="flex items-start justify-between gap-4 border-b border-hairline px-5 py-4">
          <div className="min-w-0">
            {title && <h2 className="text-sm font-semibold text-ink">{title}</h2>}
            {subtitle && <p className="mt-0.5 text-[13px] text-ink-3">{subtitle}</p>}
          </div>
          {action && <div className="flex shrink-0 items-center gap-2">{action}</div>}
        </header>
      )}
      <div className={flush ? '' : 'p-5'}>{children}</div>
      {footer && <footer className="border-t border-hairline bg-subtle px-5 py-3 text-[13px] text-ink-3">{footer}</footer>}
    </section>
  )
}

/** A small uppercase label for groups inside a card (e.g. "Needs your decision"). */
export function SectionLabel({ children, action }: { children: ReactNode; action?: ReactNode }) {
  return (
    <div className="mb-3 flex items-center justify-between gap-3">
      <h3 className="text-[11px] font-semibold uppercase tracking-wider text-ink-3">{children}</h3>
      {action}
    </div>
  )
}

// ------------------------------------------------------------------ numbers at a glance

/** KPI strip: one card, cells divided by hairlines. Pass <Stat> children. */
export function StatGroup({ children, columns = 4 }: { children: ReactNode; columns?: 2 | 3 | 4 | 5 | 6 }) {
  const cols = {
    2: 'sm:grid-cols-2',
    3: 'sm:grid-cols-3',
    4: 'sm:grid-cols-2 lg:grid-cols-4',
    5: 'sm:grid-cols-3 lg:grid-cols-5',
    6: 'sm:grid-cols-3 lg:grid-cols-6',
  }[columns]
  return (
    <div className="overflow-hidden rounded-xl border border-hairline bg-hairline shadow-card">
      <dl className={`grid grid-cols-2 gap-px ${cols}`}>{children}</dl>
    </div>
  )
}

export function Stat({ label, value, hint, tone }: {
  label: string; value: ReactNode; hint?: ReactNode; tone?: 'good' | 'bad' | 'attention'
}) {
  const toneClass = tone === 'good' ? 'text-good-ink' : tone === 'bad' ? 'text-red-700' : tone === 'attention' ? 'text-amber-800' : 'text-ink-3'
  return (
    <div className="bg-surface px-5 py-4">
      <dt className="text-xs font-medium text-ink-3">{label}</dt>
      <dd className="mt-1.5 text-2xl font-semibold tracking-tight text-ink tabular">{value}</dd>
      {hint && <dd className={`mt-1 text-xs ${toneClass}`}>{hint}</dd>}
    </div>
  )
}

/** @deprecated standalone tile; prefer <StatGroup><Stat/></StatGroup>. Kept for any one-off use. */
export function StatTile(props: Parameters<typeof Stat>[0]) {
  return <div className="overflow-hidden rounded-xl border border-hairline shadow-card"><Stat {...props} /></div>
}

// ------------------------------------------------------------------ badges

const TONES = {
  neutral: 'bg-gray-50 text-gray-700 ring-gray-200',
  brand: 'bg-brand-50 text-brand ring-brand-100',
  good: 'bg-green-50 text-green-800 ring-green-200',
  warn: 'bg-amber-50 text-amber-900 ring-amber-200',
  bad: 'bg-red-50 text-red-800 ring-red-200',
} as const

export type Tone = keyof typeof TONES

export function Badge({ className, tone, children }: { className?: string; tone?: Tone; children: ReactNode }) {
  return (
    <span className={`inline-flex items-center gap-1 whitespace-nowrap rounded-md px-1.5 py-0.5 text-xs font-medium ring-1 ring-inset ${className ?? TONES[tone ?? 'neutral']}`}>
      {children}
    </span>
  )
}

export function StatusBadge({ status }: { status: string }) {
  const s = dayStatus(status)
  return (
    <Badge className={s.badge}>
      <span aria-hidden className="h-1.5 w-1.5 rounded-full" style={{ background: s.color }} />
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
      {signals.map((s) => <Badge key={s} tone="neutral">{SIGNAL_LABELS[s] ?? s}</Badge>)}
    </span>
  )
}

// ------------------------------------------------------------------ controls

export function Button({ children, variant = 'primary', size = 'md', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: 'primary' | 'secondary' | 'danger' | 'ghost'; size?: 'sm' | 'md'
}) {
  const styles = {
    primary: 'bg-brand text-white shadow-card hover:bg-brand-600',
    secondary: 'border border-hairline-strong bg-surface text-ink shadow-card hover:bg-subtle',
    danger: 'border border-hairline-strong bg-surface text-red-700 shadow-card hover:border-red-200 hover:bg-red-50',
    ghost: 'text-ink-2 hover:bg-gray-100 hover:text-ink',
  }[variant]
  const sizes = size === 'sm' ? 'h-8 px-2.5 text-[13px]' : 'h-9 px-3.5 text-sm'
  return (
    <button type="button" {...props}
      className={`inline-flex shrink-0 items-center justify-center gap-1.5 whitespace-nowrap rounded-lg font-medium transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${sizes} ${styles} ${props.className ?? ''}`}>
      {children}
    </button>
  )
}

/** Segmented control: a small set of mutually exclusive views (e.g. Chart | Table). */
export function Segmented<T extends string>({ value, onChange, options, label }: {
  value: T; onChange: (v: T) => void; options: { value: T; label: string }[]; label: string
}) {
  return (
    <div role="radiogroup" aria-label={label} className="inline-flex rounded-lg bg-gray-100 p-0.5">
      {options.map((o) => (
        <button key={o.value} type="button" role="radio" aria-checked={value === o.value} onClick={() => onChange(o.value)}
          className={`h-7 rounded-md px-2.5 text-[13px] font-medium transition-colors ${value === o.value
            ? 'bg-surface text-ink shadow-card' : 'text-ink-3 hover:text-ink'}`}>
          {o.label}
        </button>
      ))}
    </div>
  )
}

export function Select({ className = '', ...props }: SelectHTMLAttributes<HTMLSelectElement>) {
  return (
    <select {...props}
      className={`h-9 rounded-lg border border-hairline-strong bg-surface px-3 pr-8 text-sm text-ink shadow-card ${className}`} />
  )
}

export const INPUT = 'h-9 w-full rounded-lg border border-hairline-strong bg-surface px-3 text-sm text-ink shadow-card placeholder:text-ink-3 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20'

/** Collapsible detail. Keeps secondary text out of the way until asked for. */
export function Disclosure({ summary, children, defaultOpen = false, className = '' }: {
  summary: ReactNode; children: ReactNode; defaultOpen?: boolean; className?: string
}) {
  return (
    <details open={defaultOpen} className={`group ${className}`}>
      <summary className="flex cursor-pointer select-none items-center gap-1.5 text-[13px] font-medium text-ink-2 hover:text-ink">
        <svg aria-hidden viewBox="0 0 16 16" className="h-3.5 w-3.5 transition-transform group-open:rotate-90">
          <path d="M6 4l4 4-4 4" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
        {summary}
      </summary>
      <div className="mt-3">{children}</div>
    </details>
  )
}

// ------------------------------------------------------------------ people

/** Initials in a circle. Colour is derived from the name so a person keeps the same avatar everywhere. */
export function Avatar({ name, size = 'md' }: { name: string; size?: 'sm' | 'md' }) {
  const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join('')
  const hues = ['bg-sky-100 text-sky-800', 'bg-violet-100 text-violet-800', 'bg-teal-100 text-teal-800',
    'bg-rose-100 text-rose-800', 'bg-amber-100 text-amber-800', 'bg-indigo-100 text-indigo-800']
  const hue = hues[[...name].reduce((a, c) => a + c.charCodeAt(0), 0) % hues.length]
  const dims = size === 'sm' ? 'h-6 w-6 text-[10px]' : 'h-8 w-8 text-xs'
  return <span aria-hidden className={`inline-flex shrink-0 items-center justify-center rounded-full font-semibold ${dims} ${hue}`}>{initials}</span>
}

// ------------------------------------------------------------------ tables

/** One look for every table. Use with a wrapping <div className={TABLE.wrap}>. */
export const TABLE = {
  wrap: 'overflow-x-auto',
  table: 'w-full text-sm',
  thead: 'bg-subtle text-left text-xs font-medium text-ink-3',
  th: 'whitespace-nowrap px-5 py-2.5 font-medium',
  thNum: 'whitespace-nowrap px-5 py-2.5 text-right font-medium',
  tbody: 'divide-y divide-hairline',
  tr: 'hover:bg-subtle/70',
  td: 'px-5 py-3 align-middle',
  tdNum: 'px-5 py-3 text-right align-middle tabular',
} as const

// ------------------------------------------------------------------ feedback

export function Spinner({ label = 'Loading…' }: { label?: string }) {
  return (
    <div role="status" className="flex items-center justify-center gap-3 py-10 text-sm text-ink-3">
      <span className="h-4 w-4 animate-spin rounded-full border-2 border-hairline border-t-brand" />
      {label}
    </div>
  )
}

export function EmptyState({ children, icon }: { children: ReactNode; icon?: ReactNode }) {
  return (
    <div className="flex flex-col items-center justify-center gap-2 rounded-lg px-4 py-8 text-center text-sm text-ink-3">
      {icon && <span aria-hidden className="text-lg">{icon}</span>}
      {children}
    </div>
  )
}

/** Inline callout. Tone carries meaning; the title always states it in words too. */
export function Notice({ tone = 'info', title, children, action }: {
  tone?: 'info' | 'warn' | 'error' | 'good'; title: ReactNode; children?: ReactNode; action?: ReactNode
}) {
  const style = {
    info: 'border-brand-100 bg-brand-50 text-brand-600',
    warn: 'border-amber-200 bg-amber-50 text-amber-950',
    error: 'border-red-200 bg-red-50 text-red-900',
    good: 'border-green-200 bg-green-50 text-green-900',
  }[tone]
  const icon = { info: 'i', warn: '!', error: '!', good: '✓' }[tone]
  return (
    <div role="status" className={`flex items-start gap-3 rounded-xl border px-4 py-3 text-sm ${style}`}>
      <span aria-hidden className="mt-0.5 inline-flex h-4 w-4 shrink-0 items-center justify-center rounded-full bg-current/10 text-[11px] font-bold">{icon}</span>
      <div className="min-w-0 flex-1">
        <p className="font-medium">{title}</p>
        {children && <div className="mt-0.5 opacity-90">{children}</div>}
      </div>
      {action}
    </div>
  )
}

export function ErrorNote({ error }: { error: unknown }) {
  const message = error instanceof Error ? error.message : 'Something went wrong'
  return <Notice tone="error" title={message} />
}
