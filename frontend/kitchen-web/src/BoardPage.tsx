import {
  api,
  ApiError,
  errorMessage,
  Icon,
  LogoMark,
  minutesSince,
  useLiveUpdates,
  useLogout,
  useMe,
  useToast,
  type Order,
} from '@pizza/shared'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { COLUMNS, groupByStatus, isActive, LATE_AFTER_MINUTES, splitExtras, type ActiveStatus, type Column } from './board.ts'

const QUEUE = ['kitchen', 'queue'] as const

type Filter = 'ALL' | ActiveStatus

export function BoardPage() {
  const client = useQueryClient()
  const me = useMe()
  const logout = useLogout()
  const [filter, setFilter] = useState<Filter>('ALL')
  const now = useNow(30_000)

  const live = useLiveUpdates('/api/kitchen/events', 'order', () => {
    void client.invalidateQueries({ queryKey: QUEUE })
  })

  const queue = useQuery({
    queryKey: QUEUE,
    queryFn: () => api.get<Order[]>('/api/kitchen/orders'),
    refetchInterval: live === 'live' ? false : 10_000,
  })

  const groups = groupByStatus(queue.data ?? [])
  const total = Object.values(groups).reduce((n, list) => n + list.length, 0)
  const columns = filter === 'ALL' ? COLUMNS : COLUMNS.filter((c) => c.status === filter)

  return (
    <div className="kitchen">
      <header className="kitchen-header">
        <div className="kitchen-brand">
          <LogoMark size={40} />
          <span>PIZZA-licious <span className="dim">Kitchen</span></span>
        </div>
        <span className="badge badge-live kitchen-live" data-state={live}>
          {live === 'live' ? 'Live' : live === 'connecting' ? 'Connecting…' : 'Offline, refreshing every 10s'}
          {' · '}{total} active {total === 1 ? 'order' : 'orders'}
        </span>
        <div className="filter-chips" role="group" aria-label="Show orders">
          {(['ALL', ...COLUMNS.map((c) => c.status)] as Filter[]).map((f) => (
            <button key={f} type="button" aria-pressed={filter === f} onClick={() => setFilter(f)}>
              {f === 'ALL' ? 'All' : COLUMNS.find((c) => c.status === f)!.title}
              {f !== 'ALL' && <span className="chip-count">{groups[f].length}</span>}
            </button>
          ))}
        </div>
        <div className="kitchen-user">
          <span>{me.data?.name} · Employee</span>
          <button type="button" className="btn kitchen-ghost" onClick={() => logout.mutate()} disabled={logout.isPending}>
            Sign out
          </button>
        </div>
      </header>

      <main className="kitchen-main">
        {queue.isPending && <p className="page-loading dim">Loading orders…</p>}
        {queue.isError && (
          <div className="alert alert-error" role="alert"><Icon name="alert" size={22} />{errorMessage(queue.error)}</div>
        )}
        {queue.data && (
          <div className={'board' + (columns.length === 1 ? ' board-single' : '')}>
            {columns.map((column) => (
              <BoardColumn key={column.status} column={column} orders={groups[column.status]} now={now} />
            ))}
          </div>
        )}
      </main>
    </div>
  )
}

function BoardColumn({ column, orders, now }: { column: Column; orders: Order[]; now: number }) {
  return (
    <section className={'board-column col-' + column.status} aria-labelledby={`col-${column.status}`}>
      <div className="column-head">
        <h2 id={`col-${column.status}`}>{column.title}</h2>
        <span className="column-count">{orders.length}</span>
      </div>
      {orders.length === 0 && <p className="column-empty">Nothing here</p>}
      <div className="column-cards">
        {orders.map((order) => <OrderTicket key={order.id} order={order} column={column} now={now} />)}
      </div>
    </section>
  )
}

function OrderTicket({ order, column, now }: { order: Order; column: Column; now: number }) {
  const client = useQueryClient()
  const toast = useToast()
  const [confirmCancel, setConfirmCancel] = useState(false)
  const minutes = minutesSince(order.placedAt, now)
  const late = minutes >= LATE_AFTER_MINUTES

  const change = useMutation({
    mutationFn: (action: 'ADVANCE' | 'CANCEL') =>
      api.patch<Order>(`/api/kitchen/orders/${order.id}/status`, { action, version: order.version }),
    onSuccess: (updated) => {
      client.setQueryData<Order[]>(QUEUE, (list) =>
        list?.flatMap((o) => (o.id !== updated.id ? [o] : isActive(updated.status) ? [updated] : [])))
    },
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) {
        toast(<><strong>Order #{order.id} was already changed by someone else.</strong> Your click didn't change anything. The board is up to date.</>)
      } else {
        toast(errorMessage(error))
      }
      setConfirmCancel(false)
    },
    onSettled: () => client.invalidateQueries({ queryKey: QUEUE }),
  })

  return (
    <article className={'ticket' + (late ? ' late' : '')} aria-label={`Order ${order.id}`}>
      <div className="ticket-head">
        <span className="ticket-id">#{order.id}</span>
        <span className="ticket-customer">{order.customerName}</span>
        <span className={'ticket-timer' + (late ? ' late' : '')} title="Minutes since the order was placed">
          <Icon name="clock" size={14} />
          {minutes} min
        </span>
      </div>

      <ul className="ticket-items">
        {order.items.map((item) => (
          <li key={item.id}>
            <span className="ticket-item-name">{item.name}</span>
            {item.details.map((line, i) => (
              <span key={i} className={i === 0 ? 'ticket-meta' : 'ticket-detail'}>
                {splitExtras(line).map((part, j) =>
                  part.extra ? <mark key={j} className="extra-tag">EXTRA {part.text}</mark> : <span key={j}>{part.text}</span>)}
              </span>
            ))}
          </li>
        ))}
      </ul>

      {confirmCancel ? (
        <div className="ticket-actions confirm" role="group" aria-label={`Confirm cancelling order ${order.id}`}>
          <span>Cancel order #{order.id}?</span>
          <button type="button" className="btn ticket-cancel-yes" disabled={change.isPending} onClick={() => change.mutate('CANCEL')}>
            Yes, cancel
          </button>
          <button type="button" className="btn kitchen-ghost" onClick={() => setConfirmCancel(false)}>No</button>
        </div>
      ) : (
        <div className="ticket-actions">
          <button
            type="button"
            className="btn ticket-advance"
            disabled={change.isPending}
            onClick={() => change.mutate('ADVANCE')}
          >
            {change.isPending ? 'Saving…' : column.action}
          </button>
          {column.cancellable && (
            <button
              type="button"
              className="btn kitchen-ghost"
              aria-label={`Cancel order ${order.id}`}
              onClick={() => setConfirmCancel(true)}
            >
              Cancel
            </button>
          )}
        </div>
      )}
    </article>
  )
}

function useNow(interval: number): number {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), interval)
    return () => clearInterval(id)
  }, [interval])
  return now
}
