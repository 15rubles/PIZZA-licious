import type { Order, OrderStatus } from '@pizza/shared'

export type ActiveStatus = 'PLACED' | 'PREPARING' | 'BAKING' | 'READY'

export interface Column {
  status: ActiveStatus
  title: string
  action: string
  cancellable: boolean
}

export const COLUMNS: Column[] = [
  { status: 'PLACED', title: 'Placed', action: 'Start preparing', cancellable: true },
  { status: 'PREPARING', title: 'Preparing', action: 'Into the oven', cancellable: true },
  { status: 'BAKING', title: 'Baking', action: 'Mark ready', cancellable: false },
  { status: 'READY', title: 'Ready', action: 'Complete', cancellable: false },
]

export function groupByStatus(orders: Order[]): Record<ActiveStatus, Order[]> {
  const groups: Record<ActiveStatus, Order[]> = { PLACED: [], PREPARING: [], BAKING: [], READY: [] }
  for (const order of orders) {
    if (order.status in groups) groups[order.status as ActiveStatus].push(order)
  }
  for (const list of Object.values(groups)) {
    list.sort((a, b) => (a.placedAt ?? a.createdAt).localeCompare(b.placedAt ?? b.createdAt))
  }
  return groups
}

export const LATE_AFTER_MINUTES = 15

export function isActive(status: OrderStatus): status is ActiveStatus {
  return COLUMNS.some((c) => c.status === status)
}

export function splitExtras(line: string): Array<{ text: string; extra: boolean }> {
  return line
    .split(/([^\s,:][^,:]*?\s\(extra\))/g)
    .filter((part) => part !== '')
    .map((part) => {
      const extra = part.endsWith(' (extra)')
      return { text: extra ? part.slice(0, -' (extra)'.length) : part, extra }
    })
}
