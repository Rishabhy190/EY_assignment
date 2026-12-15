import { useEffect, useRef } from 'react'
import { useQuery } from '@tanstack/react-query'
import { managerApi } from '../../api/endpoints'
import { AttendanceCalendar, HistoryStats } from '../../components/AttendanceHistory'
import { Avatar, Button, ErrorNote, Spinner } from '../../components/ui'
import { formatDay } from '../../lib/format'

/** Side panel with one member's 30-day history (server checks the manager manages this member). */
export function MemberDrawer({ teamId, userId, timeZone, onClose }: {
  teamId: string; userId: string; timeZone?: string; onClose: () => void
}) {
  const panel = useRef<HTMLElement>(null)
  const history = useQuery({
    queryKey: ['team', teamId, 'member', userId],
    queryFn: () => managerApi.memberHistory(teamId, userId),
  })
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])
  // Move focus into the dialog on open and give it back to whatever opened it on close.
  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null
    panel.current?.focus()
    return () => opener?.focus()
  }, [])

  const name = history.data?.name ?? 'Member'
  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-gray-900/30" onClick={onClose}>
      <aside ref={panel} tabIndex={-1} role="dialog" aria-modal="true" aria-label="Member history" onClick={(e) => e.stopPropagation()}
        className="flex h-full w-full max-w-3xl flex-col bg-page shadow-pop focus:outline-none">
        <header className="flex items-center gap-3 border-b border-hairline bg-surface px-5 py-4 sm:px-6">
          <Avatar name={name} />
          <div className="min-w-0 flex-1">
            <h2 className="truncate text-base font-semibold text-ink">{name}</h2>
            <p className="text-xs text-ink-3">
              {history.data ? `${formatDay(history.data.from)} – ${formatDay(history.data.to)}` : 'Attendance history'}
            </p>
          </div>
          <Button variant="ghost" size="sm" onClick={onClose} aria-label="Close" title="Close (Esc)">
            <svg aria-hidden viewBox="0 0 16 16" className="h-4 w-4">
              <path d="M4 4l8 8M12 4l-8 8" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" />
            </svg>
            <span className="sr-only">Close</span>
          </Button>
        </header>
        <div className="flex-1 overflow-y-auto p-5 sm:p-6">
          {history.isPending ? <Spinner /> : history.isError ? <ErrorNote error={history.error} /> : (
            <div className="space-y-6">
              <HistoryStats history={history.data} />
              <AttendanceCalendar history={history.data} timeZone={timeZone} />
            </div>
          )}
        </div>
      </aside>
    </div>
  )
}
