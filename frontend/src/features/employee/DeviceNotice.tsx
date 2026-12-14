import type { ReactNode } from 'react'
import type { UseQueryResult } from '@tanstack/react-query'
import type { DeviceIdentity } from '../../device/deviceKey'

/** Explains why attendance cannot be recorded from this browser, if it cannot. Silent when all is well. */
export function DeviceNotice({ query }: { query: UseQueryResult<DeviceIdentity> }) {
  if (query.isPending) return null
  if (query.isError) {
    return <Notice tone="error" title="This browser cannot record attendance">{query.error.message}</Notice>
  }
  const { device } = query.data
  switch (device.status) {
    case 'ACTIVE':
      return null
    case 'PENDING_APPROVAL':
      return (
        <Notice tone="warn" title="This device is waiting for your manager’s approval">
          You already have an approved device{device.sharedInstallation ? ', and this browser is also used by another employee' : ''}.
          To stop attendance being recorded from someone else’s phone, a new device only counts once your manager approves it.
        </Notice>
      )
    default:
      return (
        <Notice tone="error" title={`This device was ${device.status === 'REJECTED' ? 'rejected' : 'revoked'}`}>
          Attendance from this browser is not accepted. Ask your manager if you think this is a mistake.
        </Notice>
      )
  }
}

function Notice({ tone, title, children }: { tone: 'warn' | 'error'; title: string; children: ReactNode }) {
  const style = tone === 'warn' ? 'border-yellow-300 bg-yellow-50 text-yellow-950' : 'border-red-200 bg-red-50 text-red-900'
  return (
    <div role="status" className={`rounded-xl border px-4 py-3 text-sm ${style}`}>
      <p className="font-semibold"><span aria-hidden>{tone === 'warn' ? '⏳ ' : '⚠ '}</span>{title}</p>
      <p className="mt-1">{children}</p>
    </div>
  )
}
