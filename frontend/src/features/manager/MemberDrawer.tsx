import { useEffect } from 'react'
import { useQuery } from '@tanstack/react-query'
import { managerApi } from '../../api/endpoints'
import { AttendanceCalendar, HistoryStats } from '../../components/AttendanceHistory'
import { Button, ErrorNote, Spinner } from '../../components/ui'

/** Side panel with one member's 30-day history (server checks the manager manages this member). */
export function MemberDrawer({ teamId, userId, onClose }: { teamId: string; userId: string; onClose: () => void }) {
  const history = useQuery({
    queryKey: ['team', teamId, 'member', userId],
    queryFn: () => managerApi.memberHistory(teamId, userId),
  })
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-black/30" onClick={onClose}>
      <aside role="dialog" aria-modal="true" aria-label="Member history" onClick={(e) => e.stopPropagation()}
        className="h-full w-full max-w-3xl overflow-y-auto bg-page p-4 shadow-xl sm:p-6">
        <div className="mb-4 flex items-center justify-between gap-3">
          <h2 className="text-xl font-semibold">{history.data?.name ?? 'Member'}</h2>
          <Button variant="secondary" onClick={onClose}>Close</Button>
        </div>
        {history.isPending ? <Spinner /> : history.isError ? <ErrorNote error={history.error} /> : (
          <div className="space-y-4">
            <HistoryStats history={history.data} />
            <AttendanceCalendar history={history.data} />
          </div>
        )}
      </aside>
    </div>
  )
}
