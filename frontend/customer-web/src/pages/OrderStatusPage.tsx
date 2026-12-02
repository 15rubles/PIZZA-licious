import {
  canCancel,
  errorMessage,
  formatDateTime,
  formatTime,
  Icon,
  money,
  STATUS_FLOW,
  STATUS_LABEL,
  useLiveUpdates,
  type Order,
  type OrderStatus,
} from '@pizza/shared'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { keys, orderApi, useOrder, useOrderAction } from '../data.ts'
import { Totals } from './CartPage.tsx'
import { OrdersTable } from './OrdersPage.tsx'

const COPY: Record<OrderStatus, { head: string; sub: string }> = {
  DRAFT: { head: 'Not placed yet', sub: 'This order is still in your cart.' },
  PLACED: { head: 'Order received', sub: 'The kitchen will start on it in a moment.' },
  PREPARING: { head: 'We are making your pizza', sub: 'Dough stretched, toppings going on.' },
  BAKING: { head: 'Your order is in the oven', sub: 'Almost there.' },
  READY: { head: 'Ready for pickup', sub: 'Come grab it while it is hot.' },
  COMPLETED: { head: 'Enjoy your meal', sub: 'Thanks for ordering with PIZZA-licious.' },
  CANCELLED: { head: 'Order cancelled', sub: 'Nothing will be made for this order.' },
}

export function OrderStatusPage() {
  const id = Number(useParams().id)
  const order = useOrder(id)
  const client = useQueryClient()

  const finished = order.data && ['COMPLETED', 'CANCELLED', 'DRAFT'].includes(order.data.status)
  const live = useLiveUpdates(finished ? null : `/api/orders/${id}/events`, 'status', () => {
    void client.invalidateQueries({ queryKey: keys.order(id) })
    void client.invalidateQueries({ queryKey: keys.mine })
  })

  if (order.isPending) return <p className="page-loading">Loading order…</p>
  if (order.isError) {
    return (
      <main className="container narrow-page">
        <h1>Order not found</h1>
        <p className="muted">{errorMessage(order.error)}</p>
        <Link to="/orders" className="btn btn-primary">My orders</Link>
      </main>
    )
  }

  return (
    <main className="container stack-lg page-pad">
      <div className="two-col">
        <StatusPanel order={order.data} live={finished ? null : live} />
        <OrderSummary order={order.data} />
      </div>
      <section aria-labelledby="hist-h" className="stack">
        <h2 id="hist-h" className="section-title-sm">My orders</h2>
        <OrdersTable highlight={id} />
      </section>
    </main>
  )
}

function StatusPanel({ order, live }: { order: Order; live: string | null }) {
  const copy = COPY[order.status]
  const reachedAt = (status: OrderStatus) =>
    status === 'PLACED' ? order.placedAt : order.history?.find((h) => h.to === status)?.changedAt
  const currentIndex = STATUS_FLOW.indexOf(order.status)

  return (
    <section aria-labelledby="status-h" className="col-main panel panel-lg stack-lg">
      <div className="row-between align-start">
        <div className="stack-xs">
          <span className="muted strong">Order #{order.id}{order.placedAt ? ` · placed ${formatTime(order.placedAt)}` : ''}</span>
          <h1 id="status-h" className="page-title">{copy.head}</h1>
          <span className="lead">{copy.sub}</span>
        </div>
        {live && (
          <span className="badge badge-live" data-state={live}>
            {live === 'live' ? 'Live' : live === 'connecting' ? 'Connecting…' : 'Offline'}
          </span>
        )}
      </div>

      {order.status === 'CANCELLED' ? (
        <div className="alert alert-warning"><Icon name="alert" size={22} />This order was cancelled.</div>
      ) : (
        <ol className="progress" aria-label="Order progress">
          {STATUS_FLOW.map((status, i) => {
            const done = i < currentIndex || (i === currentIndex && status === 'COMPLETED')
            const current = i === currentIndex && !done
            const reached = i <= currentIndex
            return (
              <li
                key={status}
                className={'progress-step' + (reached ? ' reached' : '') + (current ? ' current' : '') + (done ? ' done' : '')}
                aria-current={current ? 'step' : undefined}
              >
                <span className="progress-bar" />
                <span className="progress-label">
                  <span className="progress-dot">{done && <Icon name="check" size={14} />}</span>
                  {STATUS_LABEL[status]}
                </span>
                <span className="progress-time">{reached ? formatTime(reachedAt(status)) || '—' : '—'}</span>
              </li>
            )
          })}
        </ol>
      )}
    </section>
  )
}

function OrderSummary({ order }: { order: Order }) {
  const cancel = useOrderAction(orderApi.cancel)
  const [confirm, setConfirm] = useState(false)
  const hasReceipt = Boolean(order.receiptNumber)

  return (
    <aside aria-labelledby="sum-h" className="col-side panel stack">
      <h2 id="sum-h" className="panel-title">Order #{order.id}</h2>
      <ul className="summary-list">
        {order.items.map((item) => (
          <li key={item.id}>
            <span>
              <strong>{item.name}</strong>
              {item.details[0] && <span className="muted block">{item.details[0]}</span>}
            </span>
            <span className="strong">{money(item.price)}</span>
          </li>
        ))}
      </ul>
      <Totals order={order} paid={order.status !== 'DRAFT'} />

      {hasReceipt && (
        <>
          <a className="btn btn-dark btn-lg btn-block" href={`/api/orders/${order.id}/receipt?format=txt`} download>
            <Icon name="download" size={18} /> Download receipt (.txt)
          </a>
          <span className="fine-print">Receipt {order.receiptNumber} · {formatDateTime(order.placedAt)}</span>
        </>
      )}

      {cancel.isError && <div className="alert alert-error" role="alert"><Icon name="alert" size={22} />{errorMessage(cancel.error)}</div>}
      {canCancel(order.status) ? (
        confirm ? (
          <div className="confirm-row" role="group" aria-label="Confirm cancelling the order">
            <span>Cancel this order?</span>
            <button type="button" className="btn btn-danger-outline" disabled={cancel.isPending} onClick={() => cancel.mutate(order.id)}>
              Yes, cancel
            </button>
            <button type="button" className="btn btn-soft" onClick={() => setConfirm(false)}>Keep it</button>
          </div>
        ) : (
          <button type="button" className="btn btn-danger-outline btn-lg btn-block" onClick={() => setConfirm(true)}>
            Cancel order
          </button>
        )
      ) : (
        order.status !== 'CANCELLED' && order.status !== 'COMPLETED' && (
          <span className="fine-print">Orders can be cancelled until they go into the oven.</span>
        )
      )}
    </aside>
  )
}
