import type { OrderStatus } from './types.ts'

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })

export function money(amount: number | null | undefined): string {
  return usd.format(amount ?? 0)
}

const time = new Intl.DateTimeFormat('en-US', { hour: 'numeric', minute: '2-digit' })
const dayTime = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' })

export function formatTime(iso: string | null | undefined): string {
  return iso ? time.format(new Date(iso)) : ''
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return ''
  const date = new Date(iso)
  const today = new Date()
  return date.toDateString() === today.toDateString() ? 'Today, ' + time.format(date) : dayTime.format(date)
}

export function minutesSince(iso: string | null | undefined, now: number = Date.now()): number {
  if (!iso) return 0
  return Math.max(0, Math.floor((now - new Date(iso).getTime()) / 60_000))
}

export const STATUS_LABEL: Record<OrderStatus, string> = {
  DRAFT: 'Draft',
  PLACED: 'Placed',
  PREPARING: 'Preparing',
  BAKING: 'Baking',
  READY: 'Ready',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
}

export const STATUS_FLOW: OrderStatus[] = ['PLACED', 'PREPARING', 'BAKING', 'READY', 'COMPLETED']

export function canCancel(status: OrderStatus): boolean {
  return status === 'PLACED' || status === 'PREPARING'
}

export function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1)
}
