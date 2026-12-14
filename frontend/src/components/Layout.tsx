import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthProvider'
import { useSimulator } from '../features/simulator/SimulatorContext'

export function Layout() {
  const { user, logout } = useAuth()
  const { demoMode } = useSimulator()
  const links = [
    { to: '/me', label: 'My attendance', show: true },
    { to: '/team', label: 'My team', show: user?.role === 'MANAGER' },
    { to: '/organisation', label: 'Organisation', show: user?.role === 'LEADERSHIP' },
  ].filter((l) => l.show)

  return (
    <div className="min-h-screen">
      {demoMode && (
        <div className="bg-amber-100 px-4 py-1.5 text-center text-xs font-medium text-amber-900">
          DEMO MODE · location and network can be simulated · never enabled in production
        </div>
      )}
      <header className="sticky top-0 z-20 border-b border-hairline bg-surface/90 backdrop-blur">
        <div className="mx-auto flex max-w-6xl items-center gap-4 px-4 py-3">
          <NavLink to="/" className="flex items-center gap-2 font-semibold">
            <img src="/favicon.svg" alt="" className="h-7 w-7" />
            <span className="hidden sm:inline">HybridTrack</span>
          </NavLink>
          <nav className="flex flex-1 gap-1 overflow-x-auto">
            {links.map((l) => (
              <NavLink key={l.to} to={l.to}
                className={({ isActive }) => `whitespace-nowrap rounded-lg px-3 py-1.5 text-sm font-medium ${isActive ? 'bg-brand-50 text-brand' : 'text-ink-2 hover:bg-gray-100'}`}>
                {l.label}
              </NavLink>
            ))}
          </nav>
          <div className="flex items-center gap-3">
            <div className="hidden text-right text-xs leading-tight md:block">
              <div className="font-medium text-ink">{user?.fullName}</div>
              <div className="text-ink-2">{user?.role.toLowerCase()}</div>
            </div>
            <button onClick={() => logout()} className="rounded-lg px-3 py-1.5 text-sm text-ink-2 hover:bg-gray-100">
              Sign out
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-6 sm:py-8">
        <Outlet />
      </main>
    </div>
  )
}
