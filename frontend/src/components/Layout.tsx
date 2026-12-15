import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthProvider'
import { useSimulator } from '../features/simulator/SimulatorContext'
import { Avatar } from './ui'

const ROLE_LABEL = { EMPLOYEE: 'Employee', MANAGER: 'Manager', LEADERSHIP: 'Leadership' } as const

export function Layout() {
  const { user, logout } = useAuth()
  const { demoMode } = useSimulator()
  const links = [
    { to: '/me', label: 'My attendance', short: 'Me', show: true },
    { to: '/team', label: 'My team', short: 'Team', show: user?.role === 'MANAGER' },
    { to: '/organisation', label: 'Organisation', short: 'Org', show: user?.role === 'LEADERSHIP' },
  ].filter((l) => l.show)

  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-20 border-b border-hairline bg-surface/95 backdrop-blur">
        <div className="mx-auto flex h-14 max-w-7xl items-center gap-3 px-4 sm:gap-6 sm:px-6">
          <NavLink to="/" className="flex shrink-0 items-center gap-2.5">
            <img src="/favicon.svg" alt="" className="h-7 w-7" />
            <span className="hidden text-[15px] font-semibold tracking-tight sm:inline">HybridTrack</span>
          </NavLink>

          <nav aria-label="Main" className="flex h-full flex-1 items-stretch gap-1 overflow-x-auto">
            {links.map((l) => (
              <NavLink key={l.to} to={l.to}
                className={({ isActive }) => `relative flex items-center whitespace-nowrap px-2 text-sm sm:px-3 font-medium transition-colors ${isActive
                  ? 'text-ink after:absolute after:inset-x-2 after:bottom-0 sm:after:inset-x-3 after:h-0.5 after:rounded-full after:bg-brand'
                  : 'text-ink-3 hover:text-ink'}`}>
                <span className="sm:hidden">{l.short}</span><span className="hidden sm:inline">{l.label}</span>
              </NavLink>
            ))}
          </nav>

          <div className="flex shrink-0 items-center gap-3">
            {demoMode && (
              <span title="Location and network can be simulated. Never enabled in production."
                className="hidden items-center gap-1.5 rounded-full bg-amber-50 px-2.5 py-1 text-xs font-medium text-amber-900 ring-1 ring-inset ring-amber-200 sm:inline-flex">
                <span aria-hidden className="h-1.5 w-1.5 rounded-full bg-amber-500" />
                Demo mode
              </span>
            )}
            {user && (
              <div className="flex items-center gap-2.5 sm:border-l sm:border-hairline sm:pl-3">
                <span className="hidden sm:inline-flex"><Avatar name={user.fullName} /></span>
                <div className="hidden text-xs leading-tight md:block">
                  <div className="font-medium text-ink">{user.fullName}</div>
                  <div className="text-ink-3">{ROLE_LABEL[user.role]}</div>
                </div>
              </div>
            )}
            <button type="button" onClick={() => logout()}
              className="rounded-lg px-2.5 py-1.5 text-[13px] font-medium text-ink-3 transition-colors hover:bg-gray-100 hover:text-ink">
              Sign out
            </button>
          </div>
        </div>
        {demoMode && (
          <p className="border-t border-amber-200 bg-amber-50 px-4 py-1 text-center text-[11px] font-medium text-amber-900 sm:hidden">
            Demo mode · location can be simulated
          </p>
        )}
      </header>
      <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6">
        <Outlet />
      </main>
    </div>
  )
}
